package com.example.fcc

import com.example.fcc.agent.agentEffortBlocks
import com.example.fcc.agent.buildAgentRequestPayload
import com.example.fcc.model.ModelTarget
import com.example.fcc.model.ReasoningPreference
import com.example.fcc.proxy.applyCodexReasoning
import com.example.fcc.proxy.applyAnthropicAgentThinking
import com.example.fcc.proxy.applyGeminiGenerationConfig
import com.example.fcc.proxy.applyOpenAiReasoning
import com.example.fcc.proxy.withoutAnthropicThinkingHistory
import com.example.fcc.proxy.isAnthropicThinkingHistoryError
import kotlinx.serialization.json.*
import org.junit.Assert.assertEquals
import org.junit.Test

class AgentNativeEffortPayloadTest {
    private fun request() = buildAgentRequestPayload(
        "default", "## [IDENTIDADE E FLUXO DO AGENTE]",
        JsonArray(emptyList()), emptyList(), agentEffortBlocks(ReasoningPreference.CLIENT),
    )

    @Test fun codexUsesActualDistinctEffortForKnownModels() {
        val expected = listOf("medium", "low", "medium", "high", "xhigh", "max")
        val levels = listOf(ReasoningPreference.CLIENT, ReasoningPreference.LOW, ReasoningPreference.MEDIUM,
            ReasoningPreference.HIGH, ReasoningPreference.XHIGH, ReasoningPreference.MAX)
        levels.zip(expected).forEach { (level, effort) ->
            val payload = linkedMapOf<String, JsonElement>()
            applyCodexReasoning(payload, request(), ModelTarget.fromRef("openai/gpt-6.2", level))
            assertEquals(effort, payload.getValue("reasoning").jsonObject.getValue("effort").jsonPrimitive.content)
        }
    }

    @Test fun gemini25HasDistinctBudgetsAndRoomForAnswer() {
        val levels = listOf(ReasoningPreference.LOW, ReasoningPreference.CLIENT, ReasoningPreference.HIGH,
            ReasoningPreference.XHIGH, ReasoningPreference.MAX)
        val budgets = listOf(2048, 8192, 16384, 20480, 24576)
        levels.zip(budgets).forEach { (level, budget) ->
            val payload = linkedMapOf<String, JsonElement>()
            applyGeminiGenerationConfig(payload, request(), ModelTarget.fromRef("gemini/gemini-2.5-flash", level))
            val gen = payload.getValue("generationConfig").jsonObject
            assertEquals(budget, gen.getValue("thinkingConfig").jsonObject.getValue("thinkingBudget").jsonPrimitive.int)
            assertEquals(8192 + budget, gen.getValue("maxOutputTokens").jsonPrimitive.int)
        }
    }

    @Test fun anthropicAdaptiveAndManualThinkingUseSupportedParameters() {
        val adaptive = applyAnthropicAgentThinking(request(),
            ModelTarget.fromRef("anthropic/claude-opus-4-7", ReasoningPreference.XHIGH))
        assertEquals("adaptive", adaptive.getValue("thinking").jsonObject.getValue("type").jsonPrimitive.content)
        assertEquals("xhigh", adaptive.getValue("output_config").jsonObject.getValue("effort").jsonPrimitive.content)
        val manual = applyAnthropicAgentThinking(request(),
            ModelTarget.fromRef("anthropic/claude-sonnet-4-5", ReasoningPreference.MAX))
        assertEquals("enabled", manual.getValue("thinking").jsonObject.getValue("type").jsonPrimitive.content)
        assertEquals(16384, manual.getValue("thinking").jsonObject.getValue("budget_tokens").jsonPrimitive.int)
        assertEquals(24576, manual.getValue("max_tokens").jsonPrimitive.int)
    }

    @Test fun anthropicKeepsSignedHistoryAndFiltersLegacyUnsignedThinking() {
        val signed = buildJsonObject {
            put("type", "thinking"); put("thinking", ""); put("signature", "opaque-signature")
        }
        val unsigned = buildJsonObject { put("type", "thinking"); put("thinking", "legacy") }
        val text = buildJsonObject { put("type", "text"); put("text", "Resposta") }
        val message = buildJsonObject {
            put("role", "assistant"); put("content", JsonArray(listOf(unsigned, signed, text)))
        }
        val input = JsonObject(request() + ("messages" to JsonArray(listOf(message))))
        val output = applyAnthropicAgentThinking(input,
            ModelTarget.fromRef("anthropic/claude-opus-4-7", ReasoningPreference.MEDIUM))
        assertEquals(JsonArray(listOf(signed, text)),
            output.getValue("messages").jsonArray.single().jsonObject.getValue("content"))
    }

    @Test fun gemini3ReservesRoomForTheAnswerAndDeepSeekUsesSupportedEffort() {
        val gemini = linkedMapOf<String, JsonElement>()
        applyGeminiGenerationConfig(gemini, request(), ModelTarget.fromRef("gemini/gemini-3-flash-preview", ReasoningPreference.MEDIUM))
        val gen = gemini.getValue("generationConfig").jsonObject
        assertEquals("MEDIUM", gen.getValue("thinkingConfig").jsonObject.getValue("thinkingLevel").jsonPrimitive.content)
        assertEquals(16384, gen.getValue("maxOutputTokens").jsonPrimitive.int)
        val ds = linkedMapOf<String, JsonElement>()
        applyOpenAiReasoning(ds, request(), ModelTarget.fromRef("deepseek/deepseek-v4-pro", ReasoningPreference.MAX))
        assertEquals("max", ds.getValue("reasoning_effort").jsonPrimitive.content)
        assertEquals("enabled", ds.getValue("thinking").jsonObject.getValue("type").jsonPrimitive.content)
    }

    @Test fun preservedThinkingRecoveryKeepsTextAndToolsAndDoesNotApplyToOtherErrors() {
        val native = buildJsonObject { put("type", "thinking"); put("signature", "opaque") }
        val text = buildJsonObject { put("type", "text"); put("text", "Resposta") }
        val tool = buildJsonObject { put("type", "tool_use"); put("id", "tool1") }
        val assistant = buildJsonObject {
            put("role", "assistant"); put("content", JsonArray(listOf(native, text, tool)))
        }
        val input = JsonObject(request() + ("messages" to JsonArray(listOf(assistant))))
        val bound = applyAnthropicAgentThinking(input,
            ModelTarget.fromRef("anthropic/claude-sonnet-5-5", ReasoningPreference.MEDIUM))
        assertEquals("drop_block", bound.getValue("thinking").jsonObject.getValue("block_binding")
            .jsonObject.getValue("prefix_mismatch_behavior").jsonPrimitive.content)
        val clean = requireNotNull(withoutAnthropicThinkingHistory(input))
        assertEquals(JsonArray(listOf(text, tool)),
            clean.getValue("messages").jsonArray.single().jsonObject.getValue("content"))
        assertEquals(null, withoutAnthropicThinkingHistory(clean))
        assertEquals(true, isAnthropicThinkingHistoryError("Invalid signature in thinking block"))
        assertEquals(false, isAnthropicThinkingHistoryError("Invalid model"))
    }

    @Test fun externalClientDefaultIsNotRewritten() {
        val external = buildAgentRequestPayload("x", "External", JsonArray(emptyList()), emptyList())
        val payload = linkedMapOf<String, JsonElement>()
        applyCodexReasoning(payload, external, ModelTarget.fromRef("openai/gpt-6.2", ReasoningPreference.CLIENT))
        assertEquals(emptyMap<String, JsonElement>(), payload)
    }
}
