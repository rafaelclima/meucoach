package com.meucoach.app.coach

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.RandomAccessFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FileCoachModelStoreTest {
    private lateinit var context: Context
    private lateinit var scheduler: FakeScheduler
    private lateinit var store: FileCoachModelStore
    private val model = CoachModel(
        id = "test-model",
        displayName = "Teste",
        version = "1",
        fileName = "test.litertlm",
        bytes = 4,
        sha256 = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08",
        urls = listOf("https://example.invalid/test.litertlm"),
        license = CoachModelLicense.APACHE_2_0,
        minRamBytes = 1,
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, FileCoachModelStore.MODEL_ROOT).deleteRecursively()
        scheduler = FakeScheduler()
        store = FileCoachModelStore(context, scheduler)
    }

    @After
    fun tearDown() {
        File(context.filesDir, FileCoachModelStore.MODEL_ROOT).deleteRecursively()
    }

    @Test
    fun `reportInstalled writes the sidecar and installed reads it back`(): Unit = runBlocking {
        val catalog = CoachModelCatalog.default
        val part = store.partFile(catalog).apply {
            parentFile?.mkdirs()
            RandomAccessFile(this, "rw").use { it.setLength(catalog.bytes) }
        }
        store.reportInstalled(catalog, part, store.modelFile(catalog))

        val info = store.installed()
        assertThat(info).isNotNull()
        assertThat(info?.id).isEqualTo(catalog.id)
        assertThat(info?.bytes).isEqualTo(catalog.bytes)
        assertThat(store.state.value).isInstanceOf(CoachModelState.Installed::class.java)

        store.delete()
        assertThat(store.installed()).isNull()
        assertThat(File(context.filesDir, FileCoachModelStore.MODEL_ROOT).exists()).isFalse()
    }

    @Test
    fun `selectModel switches the installed lookup and null restores default`(): Unit = runBlocking {
        val catalog = CoachModelCatalog.default
        val part = store.partFile(catalog).apply {
            parentFile?.mkdirs()
            RandomAccessFile(this, "rw").use { it.setLength(catalog.bytes) }
        }
        store.reportInstalled(catalog, part, store.modelFile(catalog))

        val other = CoachModelCatalog.all.first { it != catalog }
        store.selectModel(other)
        assertThat(store.installed()).isNull()

        store.selectModel(null)
        assertThat(store.installed()?.id).isEqualTo(catalog.id)
    }

    @Test
    fun `chooseModel changes the lookup and delete keeps the other model`(): Unit = runBlocking {
        val small = CoachModelCatalog.Gemma3_1B
        val large = CoachModelCatalog.Gemma4_E2B
        install(small)
        install(large)

        store.chooseModel(large)
        assertThat(store.selectedModel().id).isEqualTo(large.id)
        assertThat(store.installed()?.id).isEqualTo(large.id)
        assertThat(store.installed(small)?.id).isEqualTo(small.id)

        store.delete(large)
        assertThat(store.installed(large)).isNull()
        assertThat(store.installed(small)?.id).isEqualTo(small.id)

        store.chooseModel(small)
        assertThat(store.installed()?.id).isEqualTo(small.id)
    }

    private fun install(model: CoachModel) {
        val part = store.partFile(model).apply {
            parentFile?.mkdirs()
            RandomAccessFile(this, "rw").use { it.setLength(model.bytes) }
        }
        store.reportInstalled(model, part, store.modelFile(model))
    }

    @Test
    fun `download refuses a model larger than the free-space budget`(): Unit = runBlocking {
        val huge = model.copy(bytes = Long.MAX_VALUE / 3)

        val started = store.download(huge)

        assertThat(started).isFalse()
        assertThat(scheduler.enqueued).isNull()
        assertThat(store.state.value).isInstanceOf(CoachModelState.InsufficientSpace::class.java)
    }

    @Test
    fun `download enqueues and refresh maps WorkManager progress`(): Unit = runBlocking {
        val started = store.download(model)

        assertThat(started).isTrue()
        assertThat(scheduler.enqueued).isEqualTo(model)
        assertThat(store.state.value).isEqualTo(CoachModelState.Downloading(0, model.bytes))

        scheduler.progress = CoachDownloadProgress(2, model.bytes)
        store.refresh()
        assertThat(store.state.value).isEqualTo(CoachModelState.Downloading(2, model.bytes))
    }

    private class FakeScheduler : CoachDownloadScheduler {
        var enqueued: CoachModel? = null
        var progress: CoachDownloadProgress? = null

        override fun enqueue(model: CoachModel) {
            enqueued = model
        }

        override suspend fun activeDownload(model: CoachModel): CoachDownloadProgress? = progress

        override fun cancel() = Unit
    }
}
