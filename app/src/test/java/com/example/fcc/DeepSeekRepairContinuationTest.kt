package com.example.fcc

import com.example.fcc.agent.DEEPSEEK_TOOL_FORMAT_REPAIR_PROMPT
import com.example.fcc.agent.buildAgentRequestPayload
import com.example.fcc.auth.*
import com.example.fcc.proxy.DeepSeekWebSseRelay
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files

class DeepSeekRepairContinuationTest {
    private val original = listOf("user" to "Crie uma calculadora", "assistant" to "Vou montar isso.")
    private val repair = "user" to DEEPSEEK_TOOL_FORMAT_REPAIR_PROMPT
    private val next = "user" to "Continue"
    private val run = DeepSeekWebLocalRun("conv", "msg", next.second, null, null, false,
        previousUserText = original.first().second)
    private val link = DeepSeekWebMessageLink("chat-1", "model", "account", "prompt",
        DeepSeekWebFingerprint.sha256Hex(original.first().second), true, 1)
    private val entry = DeepSeekWebChatSessions.Entry("chat-1", "model", "account", systemKey = "system")
    private fun hashes(turns: List<DeepSeekTurn>) = DeepSeekWebFingerprint.chain("system", turns)

    @Test fun confirmedRepairSurvivesRestartAndOnlyNextMessageIsSent() {
        val folder = Files.createTempDirectory("fcc-repair").toFile()
        try {
            val disk = DeepSeekWebSessionDisk(folder.resolve("sessions.bin"))
            val request = original + repair
            val saved = DeepSeekWebChatSessions(disk = disk)
            assertTrue(saved.putConfirmed("scope", hashes(request).last(), entry))
            val restored = DeepSeekWebChatSessions(disk = disk)
            val nextTurns = request + next
            val found = requireNotNull(restored.find(hashes(nextTurns), nextTurns, "model", "account"))
            assertEquals("chat-1", found.chatId)
            assertEquals(listOf(next), found.newTurns)
            assertNull(restored.latest("scope", "model", "other-account"))
            assertNull(restored.latest("scope", "other-model", "account"))
            assertNull(restored.latest("other-scope", "model", "account"))
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test fun legacyCheckpointRequiresAnExactRepairReceiptAndPriorLink() {
        val sessions = DeepSeekWebChatSessions()
        val receipt = entry.copy(confirmedKey = hashes(original + repair).last())
        val legacy = original + next
        fun restore(turns: List<DeepSeekTurn> = legacy, prior: DeepSeekWebMessageLink = link,
                    latest: DeepSeekWebChatSessions.Entry = receipt) =
            sessions.fromMissingRepair(latest, hashes(turns), turns, run, prior, "system")
        assertNull(sessions.fromConfirmed(receipt, hashes(legacy), legacy))
        assertEquals(listOf(next), restore()?.newTurns)
        assertEquals("chat-1", restore()?.chatId)
        assertNull(restore(original.take(1) + next))
        assertNull(restore(prior = link.copy(chatId = "other")))
        assertNull(restore(prior = link.copy(accountKey = "other")))
        assertNull(restore(prior = link.copy(userTextHash = "different")))
        assertNull(restore(latest = receipt.copy(systemKey = "different")))
        assertNull(restore(latest = receipt.copy(confirmedKey = null)))
        run.firstRequestStarted = true
        assertNull(restore())
    }

    @Test fun manualRecoveryUsesAnExactOfficialChatAndNeverTreatsAQueryAsThePath() {
        val observed = DeepSeekObservedSubmission("request", "system", "chat-1", "prompt", false)
        val location = requireNotNull(deepSeekChatLocation("account", entry, observed))
        assertEquals("chat-1", location.chatId)
        val base = "https://chat.deepseek.com/"
        assertEquals(location.chatId, deepSeekChatIdFromUrl(deepSeekChatUrl(base, location.chatId) + "?x=1"))
        assertNull(deepSeekChatLocation("other", entry, observed))
        assertNull(deepSeekChatLocation("account", entry, observed.copy(chatId = "other")))
        assertNull(deepSeekChatLocation("account", entry, observed.copy(systemKey = "other")))
        assertNull(deepSeekChatLocation("account", null, observed.copy(chatId = "../bad")))
        assertNull(deepSeekChatIdFromUrl(base + "?next=/a/chat/s/other"))
        assertNull(deepSeekChatIdFromUrl(base + "a/chat/s/id/extra"))
        assertNull(deepSeekChatIdFromUrl("https://example.org/a/chat/s/other"))
    }

    @Test fun repairWithUnchangedToolsShowsCurrentFileEnvelopeAndEscapedHtmlIsAcceptedOnce() = runTest {
        val tools = Json.parseToJsonElement("""[{"name":"write_file","input_schema":{"type":"object",
            "properties":{"path":{"type":"string"},"content":{"type":"string"}},"required":["path","content"]}}]""").jsonArray
        val request = buildAgentRequestPayload("model", "[IDENTIDADE E FLUXO DO AGENTE]", tools,
            emptyList(), deepSeekToolFormatRepair = true)
        val old = requireNotNull(DeepSeekWebTerminal.forRequest(request, "old"))
        val current = requireNotNull(DeepSeekWebTerminal.forRequest(request, "current"))
        val plan = planDeepSeekWebFollowUp(request, listOf(repair), current, deepSeekInstructionHashes(request, old))
        assertTrue(plan.text.contains(current.opening + """{"tool":"""))
        assertTrue(plan.text.contains("write_file"))
        assertTrue(plan.text.contains("\\n"))
        assertFalse(plan.text.contains(old.opening))
        assertFalse(plan.text.contains("run_terminal_command"))
        val frame = current.opening + """{"tool":"write_file","arguments":{"path":"index.html","content":"<button id=\"sum\">+</button>\n"}}</fcc-terminal>"""
        val call = requireNotNull(current.parseCall(frame))
        assertEquals("<button id=\"sum\">+</button>\n", call.arguments["content"]?.jsonPrimitive?.content)
        assertNull(current.parseCall(frame.replace(current.opening, old.opening)))
        assertNull(current.parseCall(frame.replace("write_file", "edit_file")))
        assertNull(current.parseCall(frame.replace("content", "invalid")))
        val events = mutableListOf<String>()
        val relay = DeepSeekWebSseRelay("deepseek_web", current) { events += it }
        for (part in frame.chunked(3)) {
            val chunk = buildJsonObject { put("p", "response/content"); put("v", part) }
            relay.onSseLine("data: $chunk")
        }
        relay.finish(allowTerminalCall = true)
        assertEquals(1, events.count { it.contains("\"type\":\"tool_use\"") })
        assertFalse(relay.collectedText.contains("fcc-terminal"))
    }
}
