package com.example.fcc

import com.example.fcc.auth.DeepSeekWebTerminal
import com.example.fcc.proxy.DeepSeekWebSseRelay
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepSeekTerminalTaggedCloseTest {
    private val id = "4f0469fe-01c"
    private fun terminal() = requireNotNull(DeepSeekWebTerminal.forRequest(buildJsonObject {
        put("system", "[IDENTIDADE E FLUXO DO AGENTE]")
        put("tools", buildJsonArray { add(buildJsonObject { put("name", "run_terminal_command") }) })
    }, id))

    private suspend fun stream(frame: String): String {
        val events = mutableListOf<String>()
        val relay = DeepSeekWebSseRelay("deepseek_web", terminal()) { events.add(it) }
        for (part in frame.chunked(1)) {
            val chunk = buildJsonObject { put("p", "response/content"); put("v", part) }
            relay.onSseLine("data: $chunk")
        }
        relay.finish(allowTerminalCall = true)
        return events.joinToString("")
    }

    @Test fun screenshotFrameWithTaggedClosingExecutes() = runTest {
        val frame = """<fcc-terminal:$id>{"command":"dumpsys usagestats","timeout_ms":30000}</fcc-terminal:$id>"""
        val events = stream(frame)
        assertTrue(events.contains("run_terminal_command"))
        assertTrue(events.contains("\"stop_reason\":\"tool_use\""))
        assertFalse(events.contains("a chamada da ferramenta veio inválida"))
    }

    @Test fun bothValidClosingsWorkAndDifferentClosingIdIsRejected() = runTest {
        val start = """<fcc-terminal:$id>{"command":"pwd"}"""
        assertTrue(stream(start + "</fcc-terminal>").contains("\"stop_reason\":\"tool_use\""))
        assertTrue(stream(start + "</fcc-terminal:$id>").contains("\"stop_reason\":\"tool_use\""))
        val invalid = stream(start + "</fcc-terminal:outro-id>")
        assertFalse(invalid.contains("\"stop_reason\":\"tool_use\""))
        assertTrue(invalid.contains("não foi executada"))
    }
}
