package com.meucoach.proxy

import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProxyAuthTest {
    private val validToken = "a".repeat(32)

    @Test
    fun `blank token is rejected at startup`() {
        assertFailsWith<IllegalArgumentException> { requireProxyToken("") }
        assertFailsWith<IllegalArgumentException> { requireProxyToken("   ") }
    }

    @Test
    fun `short token is rejected at startup`() {
        assertFailsWith<IllegalArgumentException> { requireProxyToken("too-short") }
        assertFailsWith<IllegalArgumentException> { requireProxyToken("a".repeat(31)) }
    }

    @Test
    fun `token with minimum length is accepted`() {
        requireProxyToken(validToken)
        requireProxyToken("b".repeat(64))
    }

    @Test
    fun `authorization requires the exact token`() {
        assertTrue(isAuthorized(validToken, validToken))
        assertFalse(isAuthorized(null, validToken))
        assertFalse(isAuthorized("", validToken))
        assertFalse(isAuthorized("b".repeat(32), validToken))
        assertFalse(isAuthorized(validToken.dropLast(1), validToken))
        assertFalse(isAuthorized(validToken + "x", validToken))
    }
}
