package com.example.fcc

import com.example.fcc.auth.DeepSeekTerminalScanner
import com.example.fcc.auth.DeepSeekWebTerminal
import com.example.fcc.proxy.DeepSeekWebSseRelay
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class DeepSeekDsmlRelayTest {
    private val frame = """
        <｜｜DSML｜｜ calls>
        <｜｜DSML｜｜ invoke name="fetch_url">
        <｜｜DSML｜｜ parameter name="url" string="true">https://api.github.com/search/repositories?q=free+claude+code+in:name&per_page=20</｜｜DSML｜｜ parameter>
        <｜｜DSML｜｜ parameter name="headers" string="false">{"Accept":"application/vnd.github+json","User-Agent":"fcc-agent"}</｜｜DSML｜｜ parameter>
        </｜｜DSML｜｜ invoke>
        </｜｜DSML｜｜ calls>
    """.trimIndent()

    private fun terminal() = requireNotNull(DeepSeekWebTerminal.forRequest(buildJsonObject {
        put("system", "[IDENTIDADE E FLUXO DO AGENTE]")
        put("tools", buildJsonArray {
            add(buildJsonObject {
                put("name", "fetch_url")
                put("input_schema", buildJsonObject {
                    put("type", "object")
                    put("properties", buildJsonObject {
                        put("url", buildJsonObject { put("type", "string") })
                        put("headers", buildJsonObject { put("type", "object") })
                        put("method", buildJsonObject { put("type", "string") })
                        put("body", buildJsonObject { put("type", "string") })
                    })
                    put("required", buildJsonArray { add(JsonPrimitive("url")) })
                })
            })
            add(buildJsonObject { put("name", "run_terminal_command") })
        })
    }, "active-id"))

    private suspend fun relayFor(raw: String, allow: Boolean): Pair<String, String> {
        val emitted = mutableListOf<String>()
        val relay = DeepSeekWebSseRelay("deepseek_web", terminal()) { emitted += it }
        for (chunk in raw.chunked(1)) {
            val json = buildJsonObject { put("p", "response/content"); put("v", chunk) }
            relay.onSseLine("data: $json")
        }
        relay.finish(allowTerminalCall = allow)
        return emitted.joinToString("") to relay.collectedText.toString()
    }

    @Test fun exactUnicodeFrameIsBufferedAcrossEveryChunkSize() {
        val input = "Vou verificar.\n$frame"
        for (size in 1..input.length + 1) {
            val scanner = DeepSeekTerminalScanner(65_536)
            val visible = input.chunked(size).joinToString("") { scanner.accept(it) } + scanner.finish()
            assertEquals("Vou verificar.\n", visible)
            assertEquals(frame, scanner.completedFrame)
            assertFalse(scanner.invalidFrame)
        }
        val call = requireNotNull(terminal().parseCall(frame))
        assertEquals("fetch_url", call.name)
        assertEquals("https://api.github.com/search/repositories?q=free+claude+code+in:name&per_page=20",
            call.arguments["url"]?.jsonPrimitive?.content)
        assertEquals("fcc-agent", call.arguments["headers"]?.jsonObject?.get("User-Agent")?.jsonPrimitive?.content)
    }

    @Test fun unwrappedSingleDsmlCallFromLogIsAcceptedForReadOnlySearch() = runTest {
        val raw = """
            <｜｜DSML｜｜ invoke name="web_search">
            <｜｜DSML｜｜ parameter name="query" string="true">artificial intelligence news</｜｜DSML｜｜ parameter>
            <｜｜DSML｜｜ parameter name="mode" string="true">news</｜｜DSML｜｜ parameter>
            <｜｜DSML｜｜ parameter name="days" string="false">2</｜｜DSML｜｜ parameter>
            </｜｜DSML｜｜ invoke>
        """.trimIndent()
        val request = buildJsonObject {
            put("system", "[IDENTIDADE E FLUXO DO AGENTE]")
            put("tools", buildJsonArray { add(buildJsonObject {
                put("name", "web_search")
                put("input_schema", buildJsonObject {
                    put("type", "object")
                    put("properties", buildJsonObject {
                        put("query", buildJsonObject { put("type", "string") })
                        put("mode", buildJsonObject { put("type", "string") })
                        put("days", buildJsonObject { put("type", "integer") })
                    })
                    put("required", buildJsonArray { add(JsonPrimitive("query")) })
                })
            }) })
        }
        val tool = requireNotNull(DeepSeekWebTerminal.forRequest(request, "active-id"))
        val scanner = DeepSeekTerminalScanner(65_536)
        val visible = raw.chunked(1).joinToString("") { scanner.accept(it) } + scanner.finish()
        assertEquals("", visible)
        assertFalse(scanner.invalidFrame)
        val call = requireNotNull(tool.parseCall(requireNotNull(scanner.completedFrame)))
        assertEquals("web_search", call.name)
        assertEquals(2, call.arguments["days"]?.jsonPrimitive?.int)
        // The logged variant omits <calls> but keeps </calls>.
        val logged = "$raw\n</｜｜DSML｜｜ calls>"
        val loggedScanner = DeepSeekTerminalScanner(65_536)
        assertEquals("", logged.chunked(1).joinToString("") { loggedScanner.accept(it) } + loggedScanner.finish())
        assertFalse(loggedScanner.invalidFrame)
        val recovered = requireNotNull(tool.parseCall(requireNotNull(loggedScanner.completedFrame)))
        assertEquals("web_search", recovered.name)
        assertEquals(2, recovered.arguments["days"]?.jsonPrimitive?.int)
    }

    @Test fun validDsmlBecomesToolUseNotChatText() = runTest {
        val (events, visible) = relayFor(frame, true)
        assertTrue(events.contains("\"name\":\"fetch_url\""))
        assertTrue(events.contains("\"stop_reason\":\"tool_use\""))
        assertFalse(events.contains("DSML"))
        assertEquals("", visible)
    }

    @Test fun malformedDuplicateUnadvertisedAndUnsafeFramesNeverExecute() = runTest {
        val parameter = "<｜｜DSML｜｜ parameter name=\"method\" string=\"true\">POST</｜｜DSML｜｜ parameter>"
        for (raw in listOf(
            frame.dropLast(5), "$frame\n$frame", "$frame\ntexto",
            frame.replace("name=\"fetch_url\"", "name=\"unknown\""),
            frame.replace("name=\"fetch_url\"", "name=\"run_terminal_command\""),
            frame.replace("name=\"headers\"", "name=\"url\""),
            frame.replace("\"fcc-agent\"", "not-json"),
            frame.replace("\"User-Agent\"", "\"Authorization\""),
            frame.replace("</｜｜DSML｜｜ invoke>", "$parameter\n</｜｜DSML｜｜ invoke>"),
            "<｜｜DSML｜｜", "</｜｜DSML｜｜ calls>",
            "<fcc-terminal:active-id>{\"command\":\"pwd\"}</fcc-terminal>\n$frame",
        )) {
            val (events, visible) = relayFor(raw, true)
            assertFalse(raw, events.contains("\"type\":\"tool_use\""))
            assertFalse(raw, visible.contains("DSML"))
            assertTrue(raw, visible.contains("não foi executada"))
        }
        val (aborted, visible) = relayFor(frame, false)
        assertFalse(aborted.contains("\"type\":\"tool_use\""))
        assertFalse(visible.contains("DSML"))
    }

    @Test fun alternateAsciiMarkersAreHiddenButNeverExecuted() = runTest {
        for (raw in listOf(frame.replace("｜｜", "||"), frame.replace("｜｜", "|"))) {
            val (events, visible) = relayFor(raw, true)
            assertFalse(events.contains("\"type\":\"tool_use\""))
            assertFalse(visible.contains("DSML"))
            assertTrue(visible.contains("não foi executada"))
        }
    }

    @Test fun codeExamplesStayLiteralAndOversizedFramesStayHidden() {
        val fence = "\u0060".repeat(3)
        for (text in listOf("Exemplo: $frame", "$fence\n$frame\n$fence", "> $frame")) {
            val singleLine = if (text.startsWith("Exemplo") || text.startsWith(">")) text.replace("\n", " ") else text
            val scanner = DeepSeekTerminalScanner(65_536)
            assertEquals(singleLine, scanner.accept(singleLine) + scanner.finish())
            assertNull(scanner.completedFrame)
        }
        val scanner = DeepSeekTerminalScanner(32)
        assertEquals("", scanner.accept(frame) + scanner.finish())
        assertTrue(scanner.invalidFrame)
    }
}
