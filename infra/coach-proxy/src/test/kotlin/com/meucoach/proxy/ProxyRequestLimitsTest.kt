package com.meucoach.proxy

import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProxyRequestLimitsTest {
    @Test
    fun `rate limiter allows a burst up to the limit then rejects`() {
        var now = 0L
        val limiter = RateLimiter(limit = 3, refillPeriodMs = 60_000, nowMs = { now })

        assertTrue(limiter.tryAcquire("198.51.100.1"))
        assertTrue(limiter.tryAcquire("198.51.100.1"))
        assertTrue(limiter.tryAcquire("198.51.100.1"))
        assertTrue(!limiter.tryAcquire("198.51.100.1"))

        now += 20_000 // one third of the window: exactly one token refills.
        assertTrue(limiter.tryAcquire("198.51.100.1"))
        assertTrue(!limiter.tryAcquire("198.51.100.1"))
    }

    @Test
    fun `rate limiter keys are independent and retry-after is positive when exhausted`() {
        val limiter = RateLimiter(limit = 1, refillPeriodMs = 60_000, nowMs = { 0L })

        assertTrue(limiter.tryAcquire("198.51.100.1"))
        assertTrue(!limiter.tryAcquire("198.51.100.1"))
        assertTrue(limiter.retryAfterSeconds("198.51.100.1") > 0)
        assertTrue(limiter.tryAcquire("198.51.100.2"))
    }

    @Test
    fun `rate limiter rejects invalid configuration`() {
        assertFailsWith<IllegalArgumentException> { RateLimiter(limit = 0, refillPeriodMs = 1_000) }
        assertFailsWith<IllegalArgumentException> { RateLimiter(limit = 1, refillPeriodMs = 0) }
    }

    @Test
    fun `body at the limit is read, one byte over is rejected whole`() = runBlocking {
        val atLimit = ByteReadChannel("abc".toByteArray(Charsets.UTF_8))
        assertEquals("abc", atLimit.readTextWithLimit(3))

        val overLimit = ByteReadChannel("abcd".toByteArray(Charsets.UTF_8))
        assertNull(overLimit.readTextWithLimit(3))

        val empty = ByteReadChannel(ByteArray(0))
        assertEquals("", empty.readTextWithLimit(3))
    }

    @Test
    fun `body limit counts bytes not characters`() = runBlocking {
        // "ã" is two bytes in UTF-8: a 2-byte ceiling fits it, a 1-byte one does not.
        val fits = ByteReadChannel("ã".toByteArray(Charsets.UTF_8))
        assertEquals("ã", fits.readTextWithLimit(2))

        val doesNotFit = ByteReadChannel("ã".toByteArray(Charsets.UTF_8))
        assertNull(doesNotFit.readTextWithLimit(1))
    }
}
