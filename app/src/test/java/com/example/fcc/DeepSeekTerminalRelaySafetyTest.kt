package com.example.fcc

import com.example.fcc.agent.DEEPSEEK_TOOL_FORMAT_REJECTED
import com.example.fcc.auth.DeepSeekWebLocalRun
import com.example.fcc.auth.DeepSeekWebLocalRuns
import com.example.fcc.auth.DeepSeekWebTerminal
import com.example.fcc.proxy.DeepSeekWebSseRelay
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepSeekTerminalRelaySafetyTest {
    private val id = "458b2cd0-108"
    private fun terminal(local: Boolean = false): DeepSeekWebTerminal {
        val scope = "58fb2cd0-1080-4010-8000-000000000001"
        val run = DeepSeekWebLocalRun("c", "m", "Oi", null, null, false)
        if (local) DeepSeekWebLocalRuns.register(scope, run)
        try {
            return requireNotNull(DeepSeekWebTerminal.forRequest(buildJsonObject {
                put("system", "[IDENTIDADE E FLUXO DO AGENTE]" + if (local) "\n[FCC_SESSION_SCOPE:$scope]" else "")
                put("tools", buildJsonArray { add(buildJsonObject { put("name", "run_terminal_command") }) })
            }, id))
        } finally {
            if (local) DeepSeekWebLocalRuns.unregister(scope, run)
        }
    }

    private suspend fun relayFor(raw: String, allow: Boolean, local: Boolean = false): Pair<String, String> {
        val events = mutableListOf<String>()
        val relay = DeepSeekWebSseRelay("deepseek_web", terminal(local)) { events += it }
        for (chunk in raw.chunked(7)) {
            val json = buildJsonObject { put("p", "response/content"); put("v", chunk) }
            relay.onSseLine("data: $json")
        }
        relay.finish(allowTerminalCall = allow)
        return events.joinToString("") to relay.collectedText.toString()
    }

    @Test fun wrongIdMalformedAndDuplicateNeverRun() = runTest {
        val valid = """<fcc-terminal:$id>{"command":"pwd"}</fcc-terminal>"""
        for (raw in listOf(
            valid.replace(id, "wrong-session"),
            """<fcc-terminal:$id>{not-json}</fcc-terminal>""",
            "$valid\n$valid",
            valid.dropLast(10),
            "$valid trailing text",
        )) {
            val (events, visible) = relayFor(raw, true)
            assertFalse(events.contains("\"stop_reason\":\"tool_use\""))
            assertFalse(events.contains("\"type\":\"tool_use\""))
            assertFalse(visible.contains("<fcc-terminal:"))
            assertTrue(events.contains("não foi executada"))
        }
    }

    @Test fun abortedStreamDoesNotExecuteCompleteMarker() = runTest {
        val raw = """<fcc-terminal:$id>{"command":"pwd"}</fcc-terminal>"""
        val (events, _) = relayFor(raw, false)
        assertFalse(events.contains("\"type\":\"tool_use\""))
        assertTrue(events.contains("não foi executada"))
    }

    @Test fun localWrongIdSignalsOnlyReformatWithoutExecuting() = runTest {
        val raw = """<fcc-terminal:old-session>{"command":"pwd"}</fcc-terminal>"""
        val (events, visible) = relayFor(raw, true, local = true)
        assertTrue(events.contains("\"$DEEPSEEK_TOOL_FORMAT_REJECTED\":true"))
        assertFalse(events.contains("\"type\":\"tool_use\""))
        assertFalse(visible.contains("não foi executada"))
        assertFalse(visible.contains("old-session"))
    }

    @Test fun interruptedLocalCallDoesNotRequestReformat() = runTest {
        val (events, _) = relayFor("""<fcc-terminal:$id>{"command":"pwd"}</fcc-terminal>""",
            false, local = true)
        assertFalse(events.contains(DEEPSEEK_TOOL_FORMAT_REJECTED))
        assertFalse(events.contains("\"type\":\"tool_use\""))
    }

    @Test fun localChatWithoutToolsStillHidesAnUnauthorizedFrame() = runTest {
        val events = mutableListOf<String>()
        val relay = DeepSeekWebSseRelay("deepseek_web") { events += it }
        relay.hideNativeThinking = true
        val frame = "<fcc-terminal:old-request>{\"command\":\"pwd\"}</fcc-terminal>"
        for (chunk in frame.chunked(3)) {
            val json = buildJsonObject { put("p", "response/content"); put("v", chunk) }
            relay.onSseLine("data: $json")
        }
        relay.finish(allowTerminalCall = true)
        assertFalse(relay.collectedText.contains("pwd"))
        assertFalse(relay.collectedText.contains("fcc-terminal"))
        assertFalse(events.any { it.contains("\"type\":\"tool_use\"") })
    }

    @Test fun quotedExampleStaysPlainTextWithoutExecution() = runTest {
        val raw = """Exemplo de sintaxe: <fcc-terminal:$id>{"command":"pwd"}</fcc-terminal>"""
        val (events, visible) = relayFor(raw, true)
        assertFalse(events.contains("\"type\":\"tool_use\""))
        assertEquals(raw, visible)
    }
}
