package com.example.fcc

import com.example.fcc.model.FccConfig
import com.example.fcc.proxy.AdminAccess
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalProxyConfigTest {
    @Test
    fun defaultSetupCreatesOnePrivateTokenAndPreservesOtherSettings() {
        val initial = FccConfig(port = 9140, agentCustomization = "Respostas curtas")
        assertFalse(AdminAccess.protectedProxy(initial))
        val ready = AdminAccess.forLocalExecution(initial)
        assertTrue(AdminAccess.protectedProxy(ready))
        assertTrue(ready.proxyAuthToken.matches(Regex("[A-Za-z0-9_-]{43}")))
        assertEquals(initial.copy(proxyAuthToken = ready.proxyAuthToken), ready)
        assertSame(ready, AdminAccess.forLocalExecution(ready))
    }

    @Test
    fun existingTokenAtMinimumLengthIsKeptWhenEnablingAuthentication() {
        val initial = FccConfig(proxyAuthEnabled = false, proxyAuthToken = "a".repeat(24))
        assertEquals(initial.copy(proxyAuthEnabled = true), AdminAccess.forLocalExecution(initial))
    }

    @Test
    fun blankOrShortTokensAreReplacedBeforeLocalExecution() {
        for (token in listOf("", "  ", "a".repeat(23) + " ")) {
            val initial = FccConfig(proxyAuthEnabled = false, proxyAuthToken = token)
            val ready = AdminAccess.forLocalExecution(initial)
            assertTrue(AdminAccess.protectedProxy(ready))
            assertTrue(ready.proxyAuthToken != token)
        }
    }
}
