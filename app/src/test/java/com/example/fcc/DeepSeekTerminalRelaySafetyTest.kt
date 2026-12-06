package com.example.fcc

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
    private fun terminal() = requireNotNull(DeepSeekWebTerminal.forRequest(buildJsonObject {
        put("system", "[IDENTIDADE E FLUXO DO AGENTE]")
        put("tools", buildJsonArray { add(buildJsonObject { put("name", "run_terminal_command") }) })
    }, id))

    private suspend fun relayFor(raw: String, allow: Boolean): Pair<String, String> {
        val events = mutableListOf<String>()
        val relay = DeepSeekWebSseRelay("deepseek_web", terminal()) { events += it }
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

    @Test fun quotedExampleStaysPlainTextWithoutExecution() = runTest {
        val raw = """Exemplo de sintaxe: <fcc-terminal:$id>{"command":"pwd"}</fcc-terminal>"""
        val (events, visible) = relayFor(raw, true)
        assertFalse(events.contains("\"type\":\"tool_use\""))
        assertEquals(raw, visible)
    }
}
