package com.meucoach.proxy

import com.meucoach.core.coach.contract.CoachLivreCloudErrorCode
import com.meucoach.core.coach.contract.CoachLivreCloudEvent
import com.meucoach.core.coach.contract.CoachLivreCloudUsage
import io.ktor.client.HttpClient
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.netty.NettyApplicationCall
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respondBytesWriter
import io.ktor.server.response.respondText
import io.ktor.server.routing.RoutingCall
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.writeStringUtf8
import io.netty.channel.ChannelFutureListener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

private class LivreClientGoneException(cause: Throwable? = null) :
    CancellationException("livre client disconnected") {
    init {
        if (cause != null) initCause(cause)
    }
}

private data class LivreRunOutcome(
    val status: String,
    val usage: CoachLivreCloudUsage?,
    val model: String,
    val finishReason: String?,
)

/**
 * `POST /api/v1/coach/livre/chat` — DeepSeek-only cloud Coach Livre route
 * (ADR 0099 §2.2). Auth/rate/body/context limits are checked before any
 * upstream call; the upstream body is fully pinned by the server and the app
 * receives NDJSON events (`text_delta|tool_calls|done|error`) reusing the
 * shared CP-02 protocol. Logs are structural only and never carry payload,
 * tool arguments/results, reasoning, headers or tokens.
 */
internal class LivreChatRoute(
    private val config: LivreChatConfig,
    private val proxyToken: String,
    private val client: HttpClient,
    private val budget: CoachBudgetTracker? = null,
    private val budgetBlocking: Boolean = false,
    private val rateLimiter: RateLimiter = RateLimiter(
        limit = config.rateLimit,
        refillPeriodMs = config.rateWindowSeconds * 1000,
    ),
    private val log: (String) -> Unit = ::println,
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    suspend fun handle(call: ApplicationCall) {
        val startedMs = nowMs()
        var status = "error"
        var usage: CoachLivreCloudUsage? = null
        var modelReturned: String? = null
        var finishReason: String? = null
        var costUsd: Double? = null
        try {
            if (!isAuthorized(call.request.headers["X-Coach-Token"], proxyToken)) {
                status = "unauthorized"
                call.respondLivreError(
                    HttpStatusCode.Unauthorized,
                    CoachLivreCloudErrorCode.UNAUTHORIZED,
                )
                return
            }
            if (budgetBlocking && budget?.exhausted() == true) {
                status = "budget_exceeded"
                call.respondLivreError(
                    HttpStatusCode.ServiceUnavailable,
                    CoachLivreCloudErrorCode.BUDGET_EXCEEDED,
                )
                return
            }
            val rateKey = livreRateKey(call)
            if (!rateLimiter.tryAcquire(rateKey)) {
                status = "rate_limited"
                call.respondLivreError(
                    status = HttpStatusCode.TooManyRequests,
                    code = CoachLivreCloudErrorCode.RATE_LIMITED,
                    retryAfterSeconds = rateLimiter.retryAfterSeconds(rateKey),
                )
                return
            }
            val declaredLength = call.request.headers[HttpHeaders.ContentLength]?.toLongOrNull()
            if (declaredLength != null && declaredLength > config.maxBodyBytes) {
                status = "payload_too_large"
                call.respondLivreError(
                    HttpStatusCode.PayloadTooLarge,
                    CoachLivreCloudErrorCode.INVALID_REQUEST,
                )
                return
            }
            val payload = call.request.receiveChannel().readTextWithLimit(config.maxBodyBytes)
            if (payload == null) {
                status = "payload_too_large"
                call.respondLivreError(
                    HttpStatusCode.PayloadTooLarge,
                    CoachLivreCloudErrorCode.INVALID_REQUEST,
                )
                return
            }
            when (val parsed = parseLivreRequestBody(payload, config)) {
                is LivreRequestParse.Invalid -> {
                    status = if (parsed.tooLarge) "payload_too_large" else "invalid_request"
                    call.respondLivreError(
                        status = if (parsed.tooLarge) {
                            HttpStatusCode.PayloadTooLarge
                        } else {
                            HttpStatusCode.BadRequest
                        },
                        code = CoachLivreCloudErrorCode.INVALID_REQUEST,
                    )
                    return
                }

                is LivreRequestParse.Valid -> {
                    if (config.apiKey.isBlank()) {
                        status = "upstream_unavailable"
                        call.respondLivreError(
                            HttpStatusCode.ServiceUnavailable,
                            CoachLivreCloudErrorCode.UPSTREAM_UNAVAILABLE,
                        )
                        return
                    }
                    val outcome = streamLivre(call, parsed.messages, startedMs)
                    status = outcome.status
                    usage = outcome.usage
                    modelReturned = outcome.model
                    finishReason = outcome.finishReason
                }
            }
        } catch (e: LivreClientGoneException) {
            status = "cancelled"
        } catch (e: TimeoutCancellationException) {
            status = "timeout"
            if (!call.response.isCommitted) {
                runCatching {
                    call.respondLivreError(
                        HttpStatusCode.GatewayTimeout,
                        CoachLivreCloudErrorCode.TIMEOUT,
                    )
                }
            }
        } catch (e: CancellationException) {
            if (status == "error") status = "cancelled"
            throw e
        } catch (e: Exception) {
            status = "upstream_error"
            if (!call.response.isCommitted) {
                runCatching {
                    call.respondLivreError(
                        HttpStatusCode.BadGateway,
                        CoachLivreCloudErrorCode.UPSTREAM_ERROR,
                    )
                }
            }
        } finally {
            val finalUsage = usage
            if (finalUsage != null) {
                costUsd = estimateDeepSeekCostUsd(
                    config.model,
                    ModelUsage(
                        promptTokens = finalUsage.promptTokens,
                        completionTokens = finalUsage.completionTokens,
                        cacheHitTokens = finalUsage.promptCacheHitTokens,
                    ),
                )
                budget?.record(costUsd)
            }
            log(
                livreLogLine(
                    model = modelReturned ?: config.model,
                    status = status,
                    elapsedMs = (nowMs() - startedMs).coerceAtLeast(0),
                    usage = finalUsage,
                    costUsd = costUsd,
                    finishReason = finishReason,
                ),
            )
        }
    }

    private suspend fun streamLivre(
        call: ApplicationCall,
        messages: List<LivreMessage>,
        startedMs: Long,
    ): LivreRunOutcome {
        val upstreamBody = buildLivreUpstreamBody(config, messages)
        val clientGone = AtomicBoolean(false)
        val detach = call.attachDisconnectCancellation { clientGone.set(true) }
        var status = "upstream_error"
        var usage: CoachLivreCloudUsage? = null
        var model = config.model
        var finishReason: String? = null
        try {
            client.preparePost(config.upstreamUrl) {
                timeout {
                    requestTimeoutMillis = config.totalTimeoutMs
                    connectTimeoutMillis = minOf(5_000L, config.inactivityTimeoutMs)
                    socketTimeoutMillis = config.inactivityTimeoutMs
                }
                header(HttpHeaders.Authorization, "Bearer ${config.apiKey}")
                header(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                header(HttpHeaders.Accept, "text/event-stream")
                setBody(upstreamBody)
            }.execute { response ->
                if (response.status.value !in 200..299) {
                    response.bodyAsChannel().cancel(null)
                    if (response.status.value == 429) {
                        status = "upstream_rate_limited"
                        call.respondLivreError(
                            HttpStatusCode.ServiceUnavailable,
                            CoachLivreCloudErrorCode.RATE_LIMITED,
                        )
                    } else {
                        status = "upstream_error"
                        call.respondLivreError(
                            HttpStatusCode.BadGateway,
                            CoachLivreCloudErrorCode.UPSTREAM_ERROR,
                        )
                    }
                    return@execute
                }
                call.respondBytesWriter(
                    contentType = ContentType.parse(LIVRE_NDJSON_CONTENT_TYPE),
                    status = HttpStatusCode.OK,
                ) {
                    val outcome = streamUpstreamSse(this, response, startedMs) { clientGone.get() }
                    usage = outcome.usage
                    model = outcome.model
                    when (outcome) {
                        is LivreStreamOutcome.Done -> {
                            finishReason = outcome.finishReason.wire
                            status = "ok"
                            if (outcome.toolCalls.isNotEmpty()) {
                                writeLivreEvent(CoachLivreCloudEvent.ToolCalls(outcome.toolCalls))
                            }
                            writeLivreEvent(
                                CoachLivreCloudEvent.Done(
                                    finishReason = outcome.finishReason,
                                    model = outcome.model,
                                    usage = outcome.usage,
                                ),
                            )
                        }

                        is LivreStreamOutcome.Error -> {
                            status = statusForCode(outcome.code)
                            writeLivreEvent(CoachLivreCloudEvent.Error(outcome.code))
                        }
                    }
                }
            }
        } catch (e: LivreClientGoneException) {
            if (status == "upstream_error") status = "cancelled"
        } catch (e: TimeoutCancellationException) {
            if (status == "upstream_error") status = "timeout"
            if (!call.response.isCommitted) {
                call.respondLivreError(
                    HttpStatusCode.GatewayTimeout,
                    CoachLivreCloudErrorCode.TIMEOUT,
                )
            }
        } catch (e: CancellationException) {
            // A terminal NDJSON outcome may already have been written when the
            // Ktor request timer or a closing connection cancels the call;
            // keep that classification. Before any outcome it is a client cancel.
            if (status == "upstream_error") status = "cancelled"
        } catch (e: HttpRequestTimeoutException) {
            if (status == "upstream_error") status = "timeout"
            if (!call.response.isCommitted) {
                call.respondLivreError(
                    HttpStatusCode.GatewayTimeout,
                    CoachLivreCloudErrorCode.TIMEOUT,
                )
            }
        } catch (e: SocketTimeoutException) {
            if (status == "upstream_error") status = "timeout"
            if (!call.response.isCommitted) {
                call.respondLivreError(
                    HttpStatusCode.GatewayTimeout,
                    CoachLivreCloudErrorCode.TIMEOUT,
                )
            }
        } catch (e: ConnectTimeoutException) {
            if (status == "upstream_error") status = "timeout"
            if (!call.response.isCommitted) {
                call.respondLivreError(
                    HttpStatusCode.GatewayTimeout,
                    CoachLivreCloudErrorCode.TIMEOUT,
                )
            }
        } catch (e: IOException) {
            if (status == "upstream_error") {
                if (clientGone.get() || call.response.isCommitted || !currentCoroutineContext().isActive) {
                    status = "cancelled"
                } else {
                    status = "upstream_unavailable"
                    call.respondLivreError(
                        HttpStatusCode.ServiceUnavailable,
                        CoachLivreCloudErrorCode.UPSTREAM_UNAVAILABLE,
                    )
                }
            }
        } finally {
            detach()
        }
        return LivreRunOutcome(
            status = status,
            usage = usage,
            model = model,
            finishReason = finishReason,
        )
    }

    private suspend fun streamUpstreamSse(
        writer: ByteWriteChannel,
        response: HttpResponse,
        startedMs: Long,
        isClientGone: () -> Boolean,
    ): LivreStreamOutcome {
        val accumulator = LivreSseAccumulator(defaultModel = config.model)
        val channel = response.bodyAsChannel()
        return try {
            readLivreSseLines(
                channel = channel,
                inactivityTimeoutMs = config.inactivityTimeoutMs,
                deadlineMs = startedMs + config.totalTimeoutMs,
                nowMs = nowMs,
            ) { line ->
                accumulator.feedLine(line) { piece ->
                    writer.writeLivreEvent(CoachLivreCloudEvent.TextDelta(piece))
                }
            }
            accumulator.finish()
        } catch (e: LivreStreamException) {
            accumulatorErrorOutcome(accumulator, e.code)
        } catch (e: LivreClientGoneException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            if (!currentCoroutineContext().isActive) throw e
            accumulatorErrorOutcome(accumulator, CoachLivreCloudErrorCode.TIMEOUT)
        } catch (e: HttpRequestTimeoutException) {
            accumulatorErrorOutcome(accumulator, CoachLivreCloudErrorCode.TIMEOUT)
        } catch (e: SocketTimeoutException) {
            accumulatorErrorOutcome(accumulator, CoachLivreCloudErrorCode.TIMEOUT)
        } catch (e: ConnectTimeoutException) {
            accumulatorErrorOutcome(accumulator, CoachLivreCloudErrorCode.TIMEOUT)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            if (isClientGone() || !currentCoroutineContext().isActive) {
                throw LivreClientGoneException(e)
            }
            accumulatorErrorOutcome(accumulator, CoachLivreCloudErrorCode.UPSTREAM_UNAVAILABLE)
        } finally {
            runCatching { channel.cancel(null) }
        }
    }

    private fun accumulatorErrorOutcome(
        accumulator: LivreSseAccumulator,
        code: CoachLivreCloudErrorCode,
    ): LivreStreamOutcome.Error = LivreStreamOutcome.Error(
        code = code,
        model = accumulator.modelOrConfig,
        usage = accumulator.parsedUsage,
        chunkCount = accumulator.chunkCount,
        textDeltaCount = accumulator.textDeltaCount,
    )

    private suspend fun ByteWriteChannel.writeLivreEvent(event: CoachLivreCloudEvent) {
        try {
            writeStringUtf8(event.toNdjsonLine() + "\n")
            flush()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw LivreClientGoneException(e)
        }
    }

    private suspend fun ApplicationCall.respondLivreError(
        status: HttpStatusCode,
        code: CoachLivreCloudErrorCode,
        retryAfterSeconds: Long? = null,
    ) {
        if (retryAfterSeconds != null) {
            response.headers.append(HttpHeaders.RetryAfter, retryAfterSeconds.toString())
        }
        respondText(
            text = CoachLivreCloudEvent.Error(code).toNdjsonLine() + "\n",
            contentType = ContentType.parse(LIVRE_NDJSON_CONTENT_TYPE),
            status = status,
        )
    }

    private fun statusForCode(code: CoachLivreCloudErrorCode): String = when (code) {
        CoachLivreCloudErrorCode.TIMEOUT -> "timeout"
        CoachLivreCloudErrorCode.INVALID_RESPONSE -> "invalid_response"
        CoachLivreCloudErrorCode.UPSTREAM_ERROR -> "upstream_error"
        CoachLivreCloudErrorCode.UPSTREAM_UNAVAILABLE -> "upstream_unavailable"
        CoachLivreCloudErrorCode.LENGTH -> "length"
        CoachLivreCloudErrorCode.CONTENT_FILTER -> "content_filter"
        CoachLivreCloudErrorCode.INSUFFICIENT_SYSTEM_RESOURCE -> "insufficient_system_resource"
        CoachLivreCloudErrorCode.ABORTED -> "aborted"
        else -> code.wire
    }

    private fun livreLogLine(
        model: String,
        status: String,
        elapsedMs: Long,
        usage: CoachLivreCloudUsage?,
        costUsd: Double?,
        finishReason: String?,
    ): String {
        val cost = costUsd?.let { String.format(Locale.ROOT, "%.9f", it) } ?: "-"
        val finish = finishReason?.let { " finishReason=$it" }.orEmpty()
        val safeModel = model.filter { it.isLetterOrDigit() || it in "._-:" }.take(80).ifBlank { "-" }
        return "kind=livre model=$safeModel status=$status elapsedMs=$elapsedMs " +
            "promptTokens=${usage?.promptTokens ?: "-"} " +
            "completionTokens=${usage?.completionTokens ?: "-"} " +
            "cacheHitTokens=${usage?.promptCacheHitTokens ?: "-"} " +
            "cacheMissTokens=${usage?.promptCacheMissTokens ?: "-"} " +
            "estimatedCostUsd=$cost$finish"
    }

    private suspend fun ApplicationCall.attachDisconnectCancellation(onDisconnect: () -> Unit = {}): () -> Unit {
        val nettyCall = unwrapNettyCall() ?: return {}
        val channel = nettyCall.context.channel() ?: return {}
        val job = currentCoroutineContext()[Job] ?: return {}
        val finished = AtomicBoolean(false)
        val listener = ChannelFutureListener { _ ->
            if (!finished.get()) {
                onDisconnect()
                job.cancel(LivreClientGoneException())
            }
        }
        val closeFuture = channel.closeFuture()
        closeFuture.addListener(listener)
        return {
            finished.set(true)
            closeFuture.removeListener(listener)
        }
    }

    private fun ApplicationCall.unwrapNettyCall(): NettyApplicationCall? {
        val call = this
        if (call is NettyApplicationCall) return call
        val routingCall = call as? RoutingCall ?: return null
        val pipeline = routingCall.pipelineCall
        val engine = pipeline.engineCall
        if (engine is NettyApplicationCall) return engine
        return null
    }
}

internal fun livreRateKey(call: ApplicationCall): String = call.request.headers["X-Forwarded-For"]
    ?.substringBefore(',')
    ?.trim()
    ?.takeIf { it.isNotBlank() }
    ?: call.request.local.remoteHost
