package com.example.fcc.proxy

import com.example.fcc.model.ModelTarget
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.*

internal fun applyAnthropicAgentThinking(payload: JsonObject, target: ModelTarget): JsonObject {
    if (target.providerId != "anthropic" || !isBuiltInAgentEffortRequest(payload)) return payload
    val model = target.modelId.lowercase()
    val modern = listOf("claude-opus-5", "claude-sonnet-5", "claude-haiku-5-5",
        "claude-fable-5", "claude-mythos-5", "claude-opus-4-7", "claude-opus-4-8").any(model::startsWith)
    val adaptive = modern || model.startsWith("claude-opus-4-6") || model.startsWith("claude-sonnet-4-6")
    val manual = !adaptive && (model.startsWith("claude-3-7-sonnet") ||
        model.startsWith("claude-opus-4") || model.startsWith("claude-sonnet-4") || model.startsWith("claude-haiku-4-5"))
    val out = payload.toMutableMap()
    val preserved = anthropicUsesPreservedThinking(model)
    if (modern && "cache_control" !in out && (payload["messages"] as? JsonArray).orEmpty().size > 2)
        out["cache_control"] = buildJsonObject { put("type", "ephemeral") }
    // Only native, signed blocks are valid for the Anthropic Messages API.
    val messages = payload["messages"] as? JsonArray
    if (messages != null) out["messages"] = JsonArray(messages.mapNotNull { element ->
        val msg = element as? JsonObject ?: return@mapNotNull element
        if (msg["role"]?.jsonPrimitiveOrNull()?.contentOrNull != "assistant") return@mapNotNull element
        val blocks = msg["content"] as? JsonArray ?: return@mapNotNull element
        val valid = blocks.filter { part ->
            val block = part as? JsonObject ?: return@filter true
            block["type"]?.jsonPrimitiveOrNull()?.contentOrNull != "thinking" ||
                !block["signature"]?.jsonPrimitiveOrNull()?.contentOrNull.isNullOrBlank()
        }
        if (valid.isEmpty() && blocks.isNotEmpty()) null
        else if (valid.size == blocks.size) element
        else JsonObject(msg + ("content" to JsonArray(valid)))
    })
    if (!adaptive && !manual) return JsonObject(out)
    val effort = agentNativeEffort(target, payload, true, modern || manual, adaptive || manual)
        ?: return JsonObject(out)
    val output = payload["max_tokens"]?.jsonPrimitiveOrNull()?.intOrNull ?: 8192
    if (adaptive) {
        val actual = if (effort == "off") "low" else effort
        val cfg = (payload["output_config"] as? JsonObject)?.toMutableMap() ?: linkedMapOf()
        cfg["effort"] = JsonPrimitive(actual)
        out["output_config"] = JsonObject(cfg)
        val canDisable = !modern || model.startsWith("claude-opus-4-7") || model.startsWith("claude-opus-4-8") ||
            model.startsWith("claude-opus-5") && !model.startsWith("claude-opus-5-5") ||
            model.startsWith("claude-sonnet-5") && !model.startsWith("claude-sonnet-5-5") || model.startsWith("claude-haiku-5-5")
        out["thinking"] = buildJsonObject {
            when {
                effort == "off" && canDisable -> put("type", "disabled")
                effort == "off" && model.startsWith("claude-sonnet-5-5") -> put("type", "between_tools")
                else -> {
                    put("type", "adaptive"); put("display", "omitted")
                    // This agent can change system instructions and compact history.
                    // Let the API discard invalid preserved blocks rather than reject the turn.
                    if (preserved && hasAnthropicThinkingHistory(out["messages"]))
                        put("block_binding", buildJsonObject { put("prefix_mismatch_behavior", "drop_block") })
                }
            }
        }
        val headroom = when (actual) {
            "low" -> 2048
            "medium" -> 4096
            "high" -> 8192
            "xhigh" -> 16384
            else -> 24576
        }
        if (effort != "off") out["max_tokens"] = JsonPrimitive((output.toLong() + headroom).coerceAtMost(32768L).toInt())
    } else if (effort == "off") {
        out["thinking"] = buildJsonObject { put("type", "disabled") }
    } else {
        val budget = when (effort) {
            "low" -> 2048
            "medium" -> 4096
            "high" -> 8192
            "xhigh" -> 12288
            else -> 16384
        }
        val maxTokens = (output.toLong() + budget).coerceAtMost(32768L).toInt()
        out["max_tokens"] = JsonPrimitive(maxTokens)
        out["thinking"] = buildJsonObject {
            put("type", "enabled")
            put("budget_tokens", minOf(budget, maxTokens - 1))
        }
    }
    return JsonObject(out)
}

internal fun anthropicUsesPreservedThinking(model: String): Boolean =
    listOf("claude-sonnet-5-5", "claude-opus-5-5", "claude-haiku-5-5",
        "claude-fable-5-1", "claude-fable-5-2", "claude-mythos-5-1", "claude-mythos-5-2").any(model::startsWith)

private fun hasAnthropicThinkingHistory(messages: JsonElement?): Boolean =
    (messages as? JsonArray).orEmpty().any { message ->
        ((message as? JsonObject)?.get("content") as? JsonArray).orEmpty().any { block ->
            ((block as? JsonObject)?.get("type") as? JsonPrimitive)?.contentOrNull in setOf("thinking", "redacted_thinking")
        }
    }
