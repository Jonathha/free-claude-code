package com.example.fcc

import com.example.fcc.auth.DeepSeekWebChatSessions
import com.example.fcc.auth.DeepSeekWebFingerprint
import com.example.fcc.auth.deepSeekWebPromptHash
import com.example.fcc.proxy.DeepSeekWebSseRelay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class DeepSeekNativeEditTest {
    @Test fun exactLookupDoesNotUseOtherMessagesOrAccounts() {
        val sessions = DeepSeekWebChatSessions()
        val prefix = listOf("user" to "original")
        val old = DeepSeekWebFingerprint.chain("scope", prefix).last()
        val edited = DeepSeekWebFingerprint.chain("scope", listOf("user" to "editada")).last()
        sessions.put(old, DeepSeekWebChatSessions.Entry("chat-original", "model", "account"))
        assertEquals("chat-original", sessions.exact(old, "model", "account")?.chatId)
        assertNull(sessions.exact(edited, "model", "account"))
        assertNull(sessions.exact(old, "model", "other"))
    }

    @Test fun promptHashNormalizesTextareaLineEndingsOnly() {
        assertEquals(deepSeekWebPromptHash("a\r\nb"), deepSeekWebPromptHash("a\nb"))
        assertNotEquals(deepSeekWebPromptHash("a\nb"), deepSeekWebPromptHash("a b"))
    }

    @Test fun emptyEditResponseDoesNotConfirmSuccess() = runTest {
        val emitted = mutableListOf<String>()
        val relay = DeepSeekWebSseRelay("deepseek_web/deepseek-chat") { emitted += it }
        relay.requireResponseContent = true
        var confirmed = false
        relay.onFinishedNormally = { confirmed = true }
        relay.start()
        relay.finish(allowTerminalCall = true)
        assertFalse(confirmed)
        assertNotNull(relay.streamErrorMessage)
        assertFalse(emitted.any { it.contains("event: message_stop") })
    }

    @Test fun actualEditedResponseConfirmsSuccess() = runTest {
        val relay = DeepSeekWebSseRelay("deepseek_web/deepseek-chat") {}
        relay.requireResponseContent = true
        var confirmed = false
        relay.onFinishedNormally = { confirmed = true }
        assertTrue(relay.onSseLine("""data: {"p":"response/content","v":"Editada"}"""))
        assertFalse(relay.onSseLine("""data: {"p":"status","v":"FINISHED"}"""))
        assertEquals("Editada", relay.collectedText.toString())
        assertTrue(confirmed)
        assertNull(relay.streamErrorMessage)
    }
}
