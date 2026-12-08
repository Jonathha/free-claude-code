package com.example.fcc

import com.example.fcc.proxy.DeepSeekSegmentEnd
import com.example.fcc.proxy.DeepSeekWebSseRelay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class DeepSeekNativeContinueTest {
    @Test fun appendsContinuationInOneStreamAndDropsPrivateThinking() = runTest {
        val events = mutableListOf<String>()
        val relay = DeepSeekWebSseRelay("deepseek") { events += it }.apply {
            deferSegmentFinish = true
            hideNativeThinking = true
        }
        relay.start()
        assertTrue(relay.onSseLine("""data: {"response_message_id":2}"""))
        assertTrue(relay.onSseLine("""data: {"v":{"response":{"message_id":2,"fragments":[{"type":"THINK","content":"PRIVATE"},{"type":"RESPONSE","content":"O navio saiu"}]}}}"""))
        assertTrue(relay.onSseLine("""data: {"p":"response/status","v":"FINISHED"}"""))
        assertTrue(relay.onSseLine("data: [DONE]"))
        assertEquals(DeepSeekSegmentEnd.WEB_FINISHED, relay.segment.end)
        assertFalse(events.any { "message_stop" in it })
        assertEquals(2L, relay.segment.messageId)

        relay.segment.beginContinuation()
        assertTrue(relay.onSseLine("""data: {"response_message_id":2}"""))
        assertTrue(relay.onSseLine("""data: {"v":{"response":{"message_id":2,"fragments":[{"type":"RESPONSE","content":"O navio saiu com carga"}]}}}"""))
        assertTrue(relay.onSseLine("""data: {"p":"response/fragments/-1/content","o":"APPEND","v":" e"}"""))
        assertTrue(relay.onSseLine("""data: {"v":" chegou."}"""))
        assertTrue(relay.onSseLine("""data: {"p":"response/status","v":"FINISHED"}"""))
        relay.finish(allowTerminalCall = true)

        assertEquals("O navio saiu com carga e chegou.", relay.collectedText.toString())
        assertEquals(1, events.count { it.startsWith("event: message_start\n") })
        assertEquals(1, events.count { it.startsWith("event: message_stop\n") })
        assertFalse(events.any { "PRIVATE" in it || "thinking_delta" in it })
    }

    @Test fun rejectsDifferentMessageAndUnknownReplayWithoutChangingPriorText() = runTest {
        val inputs = listOf(
            """data: {"response_message_id":9}""",
            """data: {"v":{"response":{"message_id":2,"content":"Texto de outra resposta"}}}""",
            """data: {"v":"Trecho sem operação conhecida"}""",
        )
        for (input in inputs) {
            val relay = DeepSeekWebSseRelay("deepseek") {}.apply { deferSegmentFinish = true }
            assertTrue(relay.onSseLine("""data: {"response_message_id":2}"""))
            assertTrue(relay.onSseLine("""data: {"p":"response/content","o":"APPEND","v":"Texto recebido"}"""))
            relay.segment.beginContinuation()
            assertFalse(relay.onSseLine(input))
            assertNotNull(relay.streamErrorMessage)
            assertEquals("Texto recebido", relay.collectedText.toString())
        }
    }

    @Test fun keepsExplicitStopAndLengthDistinct() = runTest {
        for ((reason, expected) in listOf("stop" to DeepSeekSegmentEnd.STOP, "length" to DeepSeekSegmentEnd.LENGTH)) {
            val relay = DeepSeekWebSseRelay("deepseek") {}.apply { deferSegmentFinish = true }
            assertTrue(relay.onSseLine("""data: {"choices":[{"finish_reason":"$reason"}]}"""))
            assertTrue(relay.onSseLine("data: [DONE]"))
            assertEquals(expected, relay.segment.end)
        }
    }

    @Test fun confirmedLengthCanContinueAtAgentLevelWithoutExecutingTools() = runTest {
        val events = mutableListOf<String>()
        val relay = DeepSeekWebSseRelay("deepseek") { events += it }.apply { deferSegmentFinish = true }
        var saved = false
        relay.onFinishedNormally = { saved = true }
        assertTrue(relay.onSseLine("""data: {"response_message_id":2}"""))
        assertTrue(relay.onSseLine("""data: {"p":"response/content","o":"APPEND","v":"Trecho confirmado"}"""))
        assertTrue(relay.onSseLine("""data: {"choices":[{"finish_reason":"length"}]}"""))
        relay.finish(lengthReached = true)
        assertTrue(saved)
        assertNull(relay.streamErrorMessage)
        assertTrue(events.any { it.contains("\"stop_reason\":\"max_tokens\"") })
        assertFalse(events.any { it.contains("\"type\":\"tool_use\"") })
    }

    @Test fun eofRecoveryAppendsOnlyVerifiedSuffixAndRejectsDifferentText() = runTest {
        val relay = DeepSeekWebSseRelay("deepseek") {}.apply { deferSegmentFinish = true }
        assertTrue(relay.onSseLine("""data: {"response_message_id":2}"""))
        assertTrue(relay.onSseLine("""data: {"p":"response/content","o":"APPEND","v":"Parte recebida"}"""))
        assertFalse(relay.confirmRemoteCompletion("Outra mensagem"))
        assertEquals("Parte recebida", relay.collectedText.toString())
        assertTrue(relay.confirmRemoteCompletion("Parte recebida e concluída."))
        assertEquals("Parte recebida e concluída.", relay.collectedText.toString())
        assertEquals(DeepSeekSegmentEnd.WEB_FINISHED, relay.segment.end)
    }

    @Test fun terminalMetadataAfterFinishedDoesNotAppendLateText() = runTest {
        val relay = DeepSeekWebSseRelay("deepseek") {}.apply { deferSegmentFinish = true }
        assertTrue(relay.onSseLine("""data: {"p":"response/content","o":"APPEND","v":"Resposta"}"""))
        assertTrue(relay.onSseLine("""data: {"p":"response/status","v":"FINISHED"}"""))
        assertTrue(relay.onSseLine("""data: {"p":"response/has_pending_fragment","v":true}"""))
        assertTrue(relay.onSseLine("""data: {"p":"response/content","o":"APPEND","v":"Não anexar"}"""))
        assertEquals(true, relay.segment.hasPendingFragment)
        assertEquals("Resposta", relay.collectedText.toString())
        assertTrue(relay.confirmRemoteCompletion("Resposta"))
        assertEquals(false, relay.segment.hasPendingFragment)
    }

    @Test fun uncertainLengthDoesNotConfirmRemoteSession() = runTest {
        val relay = DeepSeekWebSseRelay("deepseek") {}.apply { deferSegmentFinish = true }
        var saved = false
        relay.onFinishedNormally = { saved = true }
        relay.finish(lengthReached = true)
        assertFalse(saved)
        assertNotNull(relay.streamErrorMessage)
    }
}
