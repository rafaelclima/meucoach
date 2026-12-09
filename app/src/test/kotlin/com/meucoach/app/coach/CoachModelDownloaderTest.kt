package com.meucoach.app.coach

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.net.InetSocketAddress
import java.security.MessageDigest

class CoachModelDownloaderTest {
    @get:Rule
    val temp = TemporaryFolder()

    private lateinit var server: HttpServer
    private lateinit var payload: ByteArray
    private var rangeHeader: String? = null

    @Before
    fun setUp() {
        payload = ByteArray(256 * 1024) { (it % 251).toByte() }
    }

    @After
    fun tearDown() {
        if (::server.isInitialized) server.stop(0)
    }

    @Test
    fun `resumes a partial file with Range`(): Unit = runBlocking {
        serve(rangeSupported = true)
        val part = File(temp.root, "model.part")
        part.writeBytes(payload.copyOfRange(0, 100 * 1024))
        val model = model(url())

        val result = downloader().download(model, part, freeBytes = Long.MAX_VALUE) { _, _ -> }

        assertThat(result).isEqualTo(CoachModelDownloadResult.Success)
        assertThat(part.readBytes()).isEqualTo(payload)
        assertThat(rangeHeader).isEqualTo("bytes=${100 * 1024}-")
    }

    @Test
    fun `restarts when the server ignores Range`(): Unit = runBlocking {
        serve(rangeSupported = false)
        val part = File(temp.root, "model.part")
        part.writeBytes(ByteArray(100) { 1 })
        val model = model(url())

        val result = downloader().download(model, part, freeBytes = Long.MAX_VALUE) { _, _ -> }

        assertThat(result).isEqualTo(CoachModelDownloadResult.Success)
        assertThat(part.readBytes()).isEqualTo(payload)
    }

    @Test
    fun `falls back to the next URL when the first is unavailable`(): Unit = runBlocking {
        serve(rangeSupported = true)
        val model = model("http://127.0.0.1:1/unavailable", url())

        val result = downloader().download(
            model,
            File(temp.root, "model.part"),
            freeBytes = Long.MAX_VALUE,
        ) { _, _ -> }

        assertThat(result).isEqualTo(CoachModelDownloadResult.Success)
    }

    @Test
    fun `rejects a payload whose SHA-256 does not match`(): Unit = runBlocking {
        serve(rangeSupported = true)
        val part = File(temp.root, "model.part")
        val model = model(url()).copy(sha256 = "0".repeat(64))

        val result = downloader().download(model, part, freeBytes = Long.MAX_VALUE) { _, _ -> }

        assertThat(result).isEqualTo(CoachModelDownloadResult.IntegrityMismatch)
        assertThat(part.exists()).isFalse()
    }

    @Test
    fun `reports insufficient space before opening the network`(): Unit = runBlocking {
        val model = model("http://127.0.0.1:1/never")
        val result = downloader().download(
            model,
            File(temp.root, "model.part"),
            freeBytes = 1L,
        ) { _, _ -> }

        assertThat(result).isInstanceOf(CoachModelDownloadResult.InsufficientSpace::class.java)
    }

    private fun downloader() = CoachModelDownloader()

    private fun model(vararg urls: String): CoachModel = CoachModel(
        id = "test-model",
        displayName = "Teste",
        version = "1",
        fileName = "test.litertlm",
        bytes = payload.size.toLong(),
        sha256 = sha256(payload),
        urls = urls.toList(),
        license = CoachModelLicense.APACHE_2_0,
        minRamBytes = 1,
    )

    private fun url(): String = "http://127.0.0.1:${server.address.port}/model"

    private fun serve(rangeSupported: Boolean) {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/model") { exchange ->
            rangeHeader = exchange.requestHeaders.getFirst("Range")
            val start = if (rangeSupported) {
                exchange.requestHeaders.getFirst("Range")
                    ?.removePrefix("bytes=")
                    ?.substringBefore('-')
                    ?.toLongOrNull()
                    ?.coerceIn(0, payload.size.toLong())
                    ?: 0L
            } else {
                0L
            }
            val body = payload.copyOfRange(start.toInt(), payload.size)
            if (start > 0L && rangeSupported) {
                exchange.responseHeaders.add(
                    "Content-Range",
                    "bytes $start-${payload.size - 1}/${payload.size}",
                )
                respond(exchange, 206, body)
            } else {
                respond(exchange, 200, body)
            }
        }
        server.start()
    }

    private fun respond(exchange: HttpExchange, code: Int, body: ByteArray) {
        exchange.sendResponseHeaders(code, body.size.toLong())
        exchange.responseBody.use { it.write(body) }
        exchange.close()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
