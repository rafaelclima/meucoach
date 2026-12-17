package com.meucoach.proxy

import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readAvailable
import java.io.ByteArrayOutputStream
import kotlin.math.ceil
import kotlin.math.min

/** Default ceiling for a Coach request body, in bytes (T-03). */
internal const val DEFAULT_MAX_BODY_BYTES = 256 * 1024

/** Default per-key request allowance per window (T-03). */
internal const val DEFAULT_RATE_LIMIT = 30

/** Default rate-limit window, in seconds (T-03). */
internal const val DEFAULT_RATE_WINDOW_SECONDS = 60L

/**
 * Reads the whole channel as UTF-8 text, giving up as soon as more than
 * [maxBytes] bytes arrive. Returns null instead of a truncated body so the
 * caller can answer 413 without ever buffering an oversized payload.
 */
internal suspend fun ByteReadChannel.readTextWithLimit(maxBytes: Int): String? {
    require(maxBytes >= 0) { "maxBytes must be >= 0" }
    val buffer = ByteArray(8192)
    val out = ByteArrayOutputStream(min(maxBytes, 8192))
    while (true) {
        val read = readAvailable(buffer)
        if (read == -1) break
        if (read == 0) continue
        if (out.size() + read > maxBytes) return null
        out.write(buffer, 0, read)
    }
    return out.toString(Charsets.UTF_8.name())
}

/**
 * Per-key token bucket: [limit] requests per [refillPeriodMs], refilling
 * continuously. In-memory by design (single stateless container); the point
 * is stopping a leaked shared token from draining upstream quota at full
 * speed, not billing-grade fairness.
 */
internal class RateLimiter(
    private val limit: Int,
    private val refillPeriodMs: Long,
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    init {
        require(limit > 0) { "rate limit must be > 0" }
        require(refillPeriodMs > 0) { "refill period must be > 0" }
    }

    private class Bucket(var tokens: Double, var lastMs: Long)

    private val buckets = mutableMapOf<String, Bucket>()

    @Synchronized
    fun tryAcquire(key: String): Boolean {
        val bucket = bucketFor(key)
        if (bucket.tokens < 1.0) return false
        bucket.tokens -= 1.0
        return true
    }

    /** Whole seconds until [key] would have a token again (at least 1 when exhausted). */
    @Synchronized
    fun retryAfterSeconds(key: String): Long {
        val bucket = bucketFor(key)
        if (bucket.tokens >= 1.0) return 0
        val missing = 1.0 - bucket.tokens
        val ratePerMs = limit.toDouble() / refillPeriodMs.toDouble()
        return ceil(missing / ratePerMs / 1000.0).toLong().coerceAtLeast(1)
    }

    @Synchronized
    private fun bucketFor(key: String): Bucket {
        val now = nowMs()
        val bucket = buckets.getOrPut(key) { Bucket(limit.toDouble(), now) }
        val elapsed = now - bucket.lastMs
        if (elapsed > 0) {
            val refillPerMs = limit.toDouble() / refillPeriodMs.toDouble()
            bucket.tokens = min(limit.toDouble(), bucket.tokens + elapsed * refillPerMs)
            bucket.lastMs = now
        }
        return bucket
    }
}
