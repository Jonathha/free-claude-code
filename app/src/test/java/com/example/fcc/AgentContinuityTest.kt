package com.example.fcc

import com.example.fcc.agent.*
import com.example.fcc.auth.buildDeepSeekWebFollowUp
import com.example.fcc.auth.buildDeepSeekWebPrompt
import com.example.fcc.auth.deepSeekAgentInstructionBlocks
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelFallbackEntry
import com.example.fcc.model.ReasoningPreference
import com.example.fcc.proxy.WireTranslators
import com.example.fcc.ui.screens.AssistantTimelineItem
import com.example.fcc.ui.screens.buildAssistantTimeline
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class AgentContinuityTest {
    @Test fun workUpdatesAndFinalStayOrderedAcrossEveryChunkSize() {
        val input = "[[FCC_WORK_BEGIN]]\n[[FCC_ACTIVITY: Investigando]]\nNota A\n[[FCC_ACTIVITY_DONE]]\n" +
            "[[FCC_WORK_END]]\n[[FCC_UPDATE]]\nAchei a causa.\n" +
            "[[FCC_WORK_BEGIN]]\n[[FCC_ACTIVITY: Revisando]]\nNota B\n[[FCC_ACTIVITY_DONE]]\n" +
            "[[FCC_WORK_END]]\n[[FCC_FINAL]]\nCorrigido."
        for (size in 1..input.length) {
            val parser = AgentPublicActivityParser()
            val visible = StringBuilder()
            val work = StringBuilder()
            val updates = StringBuilder()
            val steps = mutableListOf<AgentStepRecord>()
            val text: (String) -> Unit = {
                visible.append(it)
                if (parser.isUpdate) updates.append(it)
            }
            val note: (String) -> Unit = { work.append(it) }
            val activity: (String) -> Unit = {
                steps += AgentStepRecord(title = it, toolName = "progress_note", textOffset = visible.length)
            }
            input.chunked(size).forEach { parser.accept(it, text, activity, onWork = note) }
            assertFalse(parser.finish(text, activity, onWork = note))
            assertFalse(parser.needsContinuation)
            assertEquals("Achei a causa.\nCorrigido.", visible.toString())
            assertEquals("Achei a causa.\n", updates.toString())
            assertEquals("Nota A\nNota B\n", work.toString())
            val timeline = buildAssistantTimeline(visible.toString(), steps)
            assertEquals(4, timeline.size)
            assertEquals("Investigando", (timeline[0] as AssistantTimelineItem.Activity).steps.single().title)
            assertEquals("Achei a causa.", (timeline[1] as AssistantTimelineItem.Text).text)
            assertEquals("Revisando", (timeline[2] as AssistantTimelineItem.Activity).steps.single().title)
            assertEquals("Corrigido.", (timeline[3] as AssistantTimelineItem.Text).text)
        }
    }

    @Test fun updateOnlyOrMissingFinalTextRequiresContinuation() {
        val inputs = listOf(
            "[[FCC_UPDATE]]\nAchei a causa.",
            "[[FCC_UPDATE]]\nAchei a causa.\n[[FCC_WORK_BEGIN]]\nNota",
            "[[FCC_WORK_BEGIN]]\nNota\n[[FCC_WORK_END]]",
            "[[FCC_UPDATE]]\nAchei a causa.\n[[FCC_FINAL]]",
            "[[FCC_FINAL]]",
        )
        for (input in inputs) for (size in 1..input.length) {
            val parser = AgentPublicActivityParser()
            input.chunked(size).forEach { parser.accept(it, {}, {}) }
            parser.finish({}, {})
            assertTrue("size=$size input=$input", parser.needsContinuation)
        }
    }

    @Test fun protocolHistoryPreservesInterleavedWorkAndCommunication() {
        val protocol = "[[FCC_UPDATE]]\nDescoberta\n[[FCC_WORK_BEGIN]]\nNota\n[[FCC_WORK_END]]"
        val conversation = mutableListOf<JsonObject>()
        appendAssistantTurn(conversation, StreamTurnOutcome(
            "Descoberta", "", emptyList(), "end_turn",
            workNotes = "Nota", protocolText = protocol, needsContinuation = true,
        ))
        val content = conversation.single().getValue("content").jsonArray.single().jsonObject
        assertEquals(protocol, content.getValue("text").jsonPrimitive.content)
        appendContinuationPrompt(conversation, forceFinal = true)
        assertTrue(conversation.last().toString().contains("[[FCC_WORK_BEGIN]]"))
        assertTrue(conversation.last().toString().contains("[[FCC_FINAL]]"))
    }

    @Test fun promptExplainsUpdatesAndRealRecoveryCommandsInBothWebPaths() {
        val request = buildAgentRequestPayload(
            "deepseek_web/deepseek-chat", "## [IDENTIDADE E FLUXO DO AGENTE]",
            JsonArray(emptyList()), emptyList(), withAgentEngineeringGuidance(agentEffortBlocks(ReasoningPreference.HIGH)),
        )
        val full = buildDeepSeekWebPrompt(request)
        val follow = buildDeepSeekWebFollowUp(listOf("user" to "Continue."),
            instructionBlocks = deepSeekAgentInstructionBlocks(request, includeEffortGuide = false))
        for (prompt in listOf(full, follow)) {
            assertTrue(prompt.contains("[[FCC_UPDATE]]"))
            assertTrue(prompt.contains("[[FCC_FINAL]]"))
            assertTrue(prompt.contains("[[FCC_WORK_BEGIN]]"))
            assertTrue(prompt.contains("update_tasks"))
            assertTrue(prompt.contains("recall_execution"))
            assertTrue(prompt.contains("anchor e step_id"))
            assertTrue(prompt.contains("Compactação e novas tentativas internas não exigem aviso"))
        }
    }

    @Test fun overflowIsDifferentFromAccountQuotasAndOutputLimits() {
        for (message in listOf("context_length_exceeded", "Maximum context length exceeded",
            "Prompt is too long", "The conversation has reached its maximum length", "Limite de contexto atingido"))
            assertTrue(message, isContextLimitError(message))
        for (message in listOf(null, "HTTP 429 rate limit", "monthly quota exceeded", "insufficient credits",
            "output token limit exceeded", "limite de etapas", "HTTP 401"))
            assertFalse(message.orEmpty(), isContextLimitError(message))
    }

    @Test fun defaultWindowRenewsOnlyWithNewSuccessfulWorkAndHasCeiling() {
        val window = AgentWorkWindow(64)
        assertFalse(window.renew(63, 1))
        assertFalse(window.renew(64, 0))
        assertTrue(window.renew(64, 1))
        assertEquals(128, window.limit)
        assertFalse(window.renew(128, 1))
        assertTrue(window.renew(128, 2))
        assertTrue(window.renew(192, 3))
        assertEquals(256, window.limit)
        assertFalse(window.renew(256, 4))
        assertFalse(AgentWorkWindow(3).renew(3, 1))
    }

    @Test fun unusedFallbackDoesNotSetPrimaryContextBudget() {
        assertEquals(291808, contextBudget(FccConfig(model = "openai_api/gpt-6.2"), Int.MAX_VALUE).inputLimit)
        val fallback = FccConfig(model = "openai/gpt-6.2",
            modelFallbacks = listOf(ModelFallbackEntry(model = "deepseek_web/deepseek-chat")))
        val budget = contextBudget(fallback, Int.MAX_VALUE)
        assertEquals(291808, budget.inputLimit)
        assertFalse(budget.deepSeekWeb)
        val attemptedFallback = contextBudget(fallback, Int.MAX_VALUE, fallback.resolveRoute(fallback.model).fallbacks.single())
        assertEquals(291808, attemptedFallback.inputLimit)
        assertTrue(attemptedFallback.deepSeekWeb)
        val messages = listOf(agentUserMessage("Olá, contexto com acentos."))
        val request = buildAgentRequestPayload("model", "system", JsonArray(emptyList()), messages)
        assertEquals(estimateAnthropicTokens("system", JsonArray(emptyList()), messages),
            WireTranslators.countAnthropicTokens(request))
    }

    @Test fun compactionKeepsLiteralRequestAndToolPairs() {
        val old = agentUserMessage("Deixa o fundo branco")
        val current = agentUserMessage("Deixa o fundo branco")
        val call = buildJsonObject {
            put("role", "assistant")
            put("content", JsonArray(listOf(buildJsonObject { put("type", "tool_use"); put("id", "read1") })))
        }
        val result = buildJsonObject {
            put("role", "user")
            put("content", JsonArray(listOf(buildJsonObject {
                put("type", "tool_result")
                put("tool_use_id", "read1")
                put("content", "r".repeat(12_000))
            })))
        }
        assertEquals(3, compactionSplit(listOf(old, call, result, current, call, result), current, 1))
        assertEquals(1, compactionSplit(listOf(old, call, result, current), current, 20_000))
        assertNull(compactionSplit(listOf(current, call, result), current, 20_000))
    }

    @Test fun summaryBudgetHonorsRemainingAndRequiresReduction() {
        assertEquals(899, compactionSummaryBudget(20_000, 19_100, 20_000))
        assertEquals(99, compactionSummaryBudget(1_010, 910, 5_000))
        assertEquals(0, compactionSummaryBudget(4_000, 4_100, 5_000))
        assertEquals(4_096, compactionSummaryBudget(20_000, 100, 20_000))
    }

    @Test fun projectsOlderCompletedToolsDuringFirstRequestWithoutRewritingTheRequest() {
        fun call(id: String, tool: String = "read_file") = buildJsonObject {
            put("role", "assistant")
            put("content", JsonArray(listOf(buildJsonObject {
                put("type", "tool_use")
                put("id", id)
                put("name", tool)
            })))
        }
        fun result(id: String, output: String) = buildJsonObject {
            put("role", "user")
            put("content", JsonArray(listOf(buildJsonObject {
                put("type", "tool_result")
                put("tool_use_id", id)
                put("content", output)
                put("is_error", true)
                put("custom_metadata", "preserved")
            })))
        }
        val user = agentUserMessage("Deixa o fundo branco")
        val content = "BEGIN" + "a".repeat(12_000) + "END"
        val actual = (1..8).flatMap { listOf(call("read$it"), result("read$it", content)) }
        val input = listOf(user) + actual
        val tools = JsonArray(emptyList())
        val projected = projectOlderCompletedToolResults(input)
        assertNull(compactionSplit(input, user, 20_000))
        assertTrue(estimateAnthropicTokens("", tools, input) > 17_808)
        assertTrue(estimateAnthropicTokens("", tools, projected) < 17_808)
        assertSame(user, projected.first())
        assertSame(actual[0], projected[1])
        assertSame(actual.last(), projected.last())
        val oldBlock = actual[1].getValue("content").jsonArray.single().jsonObject
        val newBlock = projected[2].getValue("content").jsonArray.single().jsonObject
        assertEquals(content, oldBlock.getValue("content").jsonPrimitive.content)
        assertEquals(oldBlock - "content", newBlock - "content")
        val excerpt = newBlock.getValue("content").jsonPrimitive.content
        assertTrue(excerpt.length < 1_200 && excerpt.startsWith("BEGIN") && excerpt.endsWith("END"))

        val pending = result("pending", PENDING_TOOL_RESULT)
        val unmatched = result("unknown", content)
        val memory = result("memory", content)
        val history = listOf(agentUserMessage("Older"), call("pending"), pending, user,
            call("other"), unmatched, call("memory", "search_memory"), memory) + actual
        val projectedHistory = projectOlderCompletedToolResults(history)
        assertEquals(1, compactionSplit(history, user, 1))
        assertSame(pending, projectedHistory[2])
        assertSame(user, projectedHistory[3])
        assertSame(unmatched, projectedHistory[5])
        assertSame(memory, projectedHistory[7])
        val single = input.take(3)
        assertSame(single, projectOlderCompletedToolResults(single))
    }
}
