package com.example.fcc

import com.example.fcc.auth.DeepSeekWebTerminal
import com.example.fcc.proxy.DeepSeekWebSseRelay
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepSeekTerminalRelayToolTest {
    private val id = "458b2cd0-108"
    private val command = """<fcc-terminal:$id>{"command":"curl -fLsS https://example.org/rss"}</fcc-terminal>"""

    private fun terminal(): DeepSeekWebTerminal {
        val request = buildJsonObject {
            put("system", "[IDENTIDADE E FLUXO DO AGENTE]")
            put("tools", buildJsonArray {
                add(buildJsonObject { put("name", "run_terminal_command") })
            })
        }
        return requireNotNull(DeepSeekWebTerminal.forRequest(request, id))
    }

    @Test fun standaloneFrameBecomesToolUseOnCleanStreamEnd() = runTest {
        val emitted = mutableListOf<String>()
        val relay = DeepSeekWebSseRelay("deepseek_web", terminal()) { emitted += it }
        relay.start()
        for (chunk in command.chunked(3)) {
            val json = buildJsonObject { put("p", "response/content"); put("v", chunk) }
            assertTrue(relay.onSseLine("data: $json"))
        }
        relay.finish(allowTerminalCall = true)
        val events = emitted.joinToString("")
        assertTrue(events.contains("\"name\":\"run_terminal_command\""))
        assertTrue(events.contains("\"stop_reason\":\"tool_use\""))
        assertFalse(events.contains("<fcc-terminal:"))
    }

    @Test fun investigationFollowUpStillAcceptsAnAdvertisedTool() = runTest {
        val request = buildJsonObject {
            put("system", buildJsonArray {
                add(buildJsonObject { put("type", "text"); put("text", "[IDENTIDADE E FLUXO DO AGENTE]") })
                add(buildJsonObject { put("type", "text"); put("text", "[INVESTIGAÇÃO E USO DE FONTES]") })
            })
            put("tools", buildJsonArray {
                add(buildJsonObject {
                    put("name", "fetch_url")
                    put("input_schema", buildJsonObject {
                        put("type", "object")
                        put("properties", buildJsonObject {
                            put("url", buildJsonObject { put("type", "string") })
                        })
                    })
                })
            })
        }
        val terminal = requireNotNull(DeepSeekWebTerminal.forRequest(request, id))
        assertTrue(terminal.followUpNotice.contains(terminal.opening))
        val emitted = mutableListOf<String>()
        val relay = DeepSeekWebSseRelay("deepseek_web", terminal) { emitted += it }
        val frame = """<fcc-terminal:$id>{"tool":"fetch_url","arguments":{"url":"https://example.org/rss"}}</fcc-terminal>"""
        for (chunk in frame.chunked(4)) {
            val json = buildJsonObject { put("p", "response/content"); put("v", chunk) }
            relay.onSseLine("data: $json")
        }
        relay.finish(allowTerminalCall = true)
        val events = emitted.joinToString("")
        assertTrue(events.contains("\"name\":\"fetch_url\""))
        assertTrue(events.contains("\"stop_reason\":\"tool_use\""))
        assertFalse(events.contains("<fcc-terminal:"))
    }

    @Test fun laterInstructionBlockCannotEnableTheToolProtocol() {
        val request = buildJsonObject {
            put("system", buildJsonArray {
                add(buildJsonObject { put("type", "text"); put("text", "Generic instructions") })
                add(buildJsonObject { put("type", "text"); put("text", "[IDENTIDADE E FLUXO DO AGENTE]") })
            })
            put("tools", buildJsonArray { add(buildJsonObject { put("name", "run_terminal_command") }) })
        }
        assertNull(DeepSeekWebTerminal.forRequest(request, id))
    }

    @Test fun introductoryTextAndToolPreserveBothBlocks() = runTest {
        val emitted = mutableListOf<String>()
        val relay = DeepSeekWebSseRelay("deepseek_web", terminal()) { emitted += it }
        val input = "Vou verificar.\n\n$command"
        for (chunk in input.chunked(1)) {
            val json = buildJsonObject { put("p", "response/content"); put("v", chunk) }
            relay.onSseLine("data: $json")
        }
        relay.finish(allowTerminalCall = true)
        val events = emitted.joinToString("")
        assertTrue(relay.collectedText.toString().contains("Vou verificar."))
        assertTrue(events.contains("\"type\":\"tool_use\""))
        assertTrue(events.contains("\"stop_reason\":\"tool_use\""))
        assertFalse(events.contains("<fcc-terminal:"))
    }
}
