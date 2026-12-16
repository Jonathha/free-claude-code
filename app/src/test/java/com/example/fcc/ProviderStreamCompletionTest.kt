package com.example.fcc

import com.example.fcc.proxy.GeminiSseAnthropicRelay
import com.example.fcc.proxy.OpenAiSseAnthropicRelay
import kotlinx.coroutines.runBlocking
import okio.Buffer
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderStreamCompletionTest {
    private val openAiText = """{"choices":[{"delta":{"content":"partial"},"finish_reason":null}]}"""
    private val geminiText = """{"candidates":[{"content":{"parts":[{"text":"partial"}]}}]}"""

    private fun source(vararg frames: String) = Buffer().apply {
        frames.forEach { writeUtf8("data: $it\n\n") }
    }

    private suspend fun openAi(vararg frames: String): String {
        val events = StringBuilder()
        OpenAiSseAnthropicRelay(source(*frames), "test", { events.append(it) }).run()
        return events.toString()
    }

    private suspend fun gemini(vararg frames: String): String {
        val events = StringBuilder()
        GeminiSseAnthropicRelay(source(*frames), "test", { events.append(it) }).run()
        return events.toString()
    }

    private fun assertInterrupted(events: String) {
        assertTrue(events.contains("partial"))
        assertTrue(events.contains("event: error"))
        assertFalse(events.contains("event: message_stop"))
    }

    private fun assertCompleted(events: String) {
        assertTrue(events.contains("partial"))
        assertTrue(events.contains("event: message_stop"))
        assertFalse(events.contains("event: error"))
    }

    @Test fun openAiTextAndEofIsNotSuccess() = runBlocking {
        assertInterrupted(openAi(openAiText))
    }

    @Test fun openAiExplicitTerminalIsAccepted() = runBlocking {
        assertCompleted(openAi(openAiText, """{"choices":[{"delta":{},"finish_reason":"stop"}]}"""))
        assertCompleted(openAi(openAiText, "[DONE]"))
    }

    @Test fun openAiFilteredResponseIsNotSuccess() = runBlocking {
        assertInterrupted(openAi(openAiText, """{"choices":[{"delta":{},"finish_reason":"content_filter"}]}""", "[DONE]"))
    }

    @Test fun openAiDoneWithoutToolFinishDoesNotAuthorizeTool() = runBlocking {
        val tool = """{"choices":[{"delta":{"tool_calls":[{"index":0,"id":"call_1","function":{"name":"read_file","arguments":"{"}}]}}]}"""
        assertInterrupted(openAi(openAiText, tool, "[DONE]"))
    }

    @Test fun geminiTextAndEofIsNotSuccess() = runBlocking {
        assertInterrupted(gemini(geminiText))
    }

    @Test fun geminiFinishReasonIsRequiredAndAccepted() = runBlocking {
        assertInterrupted(gemini(geminiText, "[DONE]"))
        assertCompleted(gemini(geminiText, """{"candidates":[{"finishReason":"STOP"}]}"""))
    }

    @Test fun geminiTokenLimitIsNotMislabelledAsEndTurn() = runBlocking {
        val events = gemini(geminiText, """{"candidates":[{"finishReason":"MAX_TOKENS"}]}""")
        assertCompleted(events)
        assertTrue(events.contains("max_tokens"))
    }

    @Test fun geminiBlockedResponseIsNotSuccess() = runBlocking {
        assertInterrupted(gemini(geminiText, """{"candidates":[{"finishReason":"SAFETY"}]}"""))
    }
}
