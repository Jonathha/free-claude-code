package com.example.fcc.agent

import com.example.fcc.auth.DeepSeekWebTerminal
import com.example.fcc.auth.buildDeepSeekWebPrompt
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelTarget
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal fun estimateAnthropicTokens(
    systemPrompt: String,
    toolsSchema: JsonArray,
    messages: List<JsonObject>,
): Int {
    val probe = buildJsonObject {
        put("system", systemPrompt)
        put("tools", toolsSchema)
        put("messages", JsonArray(messages))
    }
    return estimateContextElement(probe).coerceAtLeast(1)
}

internal fun estimateContextElement(element: JsonElement): Int = when (element) {
    is JsonPrimitive -> ((element.contentOrNull.orEmpty().toByteArray(Charsets.UTF_8).size + 2) / 3).coerceAtLeast(1)
    is JsonArray -> element.sumOf(::estimateContextElement) + element.size * 2
    is JsonObject -> if ((element["type"] as? JsonPrimitive)?.contentOrNull == "image") {
        // Conservative placeholder, not a provider-specific tokenizer.
        2_048
    } else element.entries.sumOf { (key, value) -> (key.length + 2) / 3 + 2 + estimateContextElement(value) }
}

internal fun estimateAgentContext(
    cfg: FccConfig, target: ModelTarget, system: String, tools: JsonArray,
    messages: List<JsonObject>, instructions: List<String>,
): Int {
    if (target.providerId != "deepseek_web") {
        return estimateAnthropicTokens((listOf(system) + instructions).joinToString("\n"), tools, messages)
    }
    val payload = withActualAgentEffort(
        buildAgentRequestPayload(cfg.model, system, tools, messages, instructions), target.reasoning,
    )
    val terminal = DeepSeekWebTerminal.forRequest(payload, "0".repeat(12))
    // Estimate the locally known history with the same renderer as a fresh web session.
    // A reused web session can have additional remote context; its explicit overflow is handled on retry.
    return estimateContextElement(JsonPrimitive(buildDeepSeekWebPrompt(payload, terminal)))
}
