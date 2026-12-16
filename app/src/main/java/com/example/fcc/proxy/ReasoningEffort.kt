package com.example.fcc.proxy

import com.example.fcc.agent.AGENT_EFFORT_GUIDE
import com.example.fcc.model.ModelTarget
import com.example.fcc.model.ReasoningPreference
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

internal fun applyOpenAiReasoning(
    out: MutableMap<String, JsonElement>,
    originalReq: JsonObject,
    target: ModelTarget,
) {
    val model = target.modelId.lowercase()
    val agent = isBuiltInAgentEffortRequest(originalReq)
    if (agent && target.providerId == "deepseek" && model.startsWith("deepseek-v4")) {
        val selected = agentNativeEffort(target, originalReq, true, true, true)
        val effort = when (selected) {
            "off", "none" -> "none"
            "low" -> "low"
            "xhigh", "max" -> "max"
            else -> "high"
        }
        out["thinking"] = buildJsonObject { put("type", if (effort == "none") "disabled" else "enabled") }
        out["reasoning_effort"] = JsonPrimitive(effort)
        if (effort != "none") {
            val output = originalReq["max_tokens"]?.jsonPrimitiveOrNull()?.intOrNull ?: 8192
            out["max_tokens"] = JsonPrimitive((output.toLong() + if (effort == "max") 16384L else 8192L)
                .coerceAtMost(65536L).toInt())
        }
        return
    }
    val modernOpenAi = target.providerId == "openai" && (model.startsWith("gpt-6") || model.startsWith("gpt-5.6"))
    val routerReasoning = target.providerId == "openrouter" && (
        model.startsWith("openai/gpt-5") || model.startsWith("openai/gpt-6") ||
        model.startsWith("anthropic/claude-4") || model.startsWith("anthropic/claude-sonnet-4") ||
        model.startsWith("anthropic/claude-opus-4") || model.startsWith("google/gemini-2.5") ||
        model.startsWith("google/gemini-3") || model.startsWith("deepseek/deepseek-v4")
    )
    val selected = agentNativeEffort(target, originalReq, modernOpenAi || routerReasoning, modernOpenAi, modernOpenAi)
    val effort = if (selected == "off" && modernOpenAi && model.startsWith("gpt-6") &&
        isBuiltInAgentEffortRequest(originalReq)) "low" else selected
    if (target.providerId == "nvidia_nim") {
        if (effort == "off") {
            out["chat_template_kwargs"] = buildJsonObject { put("enable_thinking", false) }
        } else if (effort != null) {
            out["chat_template_kwargs"] = buildJsonObject { put("enable_thinking", true) }
        }
        return
    }
    if (effort == "off") {
        out["reasoning_effort"] = JsonPrimitive("none")
    } else if (effort != null) {
        out["reasoning_effort"] = JsonPrimitive(effort)
    }
}

internal fun resolveEffortString(pref: ReasoningPreference, originalReq: JsonObject): String? {
    return when (pref) {
        ReasoningPreference.OFF -> "off"
        ReasoningPreference.LOW -> "low"
        ReasoningPreference.MEDIUM -> "medium"
        ReasoningPreference.HIGH -> "high"
        ReasoningPreference.XHIGH, ReasoningPreference.MAX -> "high"
        ReasoningPreference.CLIENT, ReasoningPreference.INHERIT -> {
            val thinking = originalReq["thinking"] as? JsonObject
            val type = thinking?.get("type")?.jsonPrimitiveOrNull()?.contentOrNull
            when (type) {
                "disabled" -> "off"
                "enabled", "adaptive" -> {
                    val budget = thinking["budget_tokens"]?.jsonPrimitiveOrNull()?.intOrNull ?: 8192
                    when {
                        budget <= 2048 -> "low"
                        budget <= 8192 -> "medium"
                        else -> "high"
                    }
                }
                else -> originalReq["reasoning_effort"]?.jsonPrimitiveOrNull()?.contentOrNull
            }
        }
    }
}

internal fun isBuiltInAgentEffortRequest(request: JsonObject): Boolean {
    val system = request["system"] as? JsonArray ?: return false
    val first = system.firstOrNull() as? JsonObject ?: return false
    if (first["text"]?.jsonPrimitiveOrNull()?.contentOrNull
            ?.contains("[IDENTIDADE E FLUXO DO AGENTE]") != true) return false
    return system.any { (it as? JsonObject)?.get("text")?.jsonPrimitiveOrNull()?.contentOrNull == AGENT_EFFORT_GUIDE }
}

internal fun agentNativeEffort(target: ModelTarget, request: JsonObject,
                               supportedDefault: Boolean, supportsExtra: Boolean, supportsMax: Boolean): String? {
    val wire = resolveEffortString(target.reasoning, request)
    if (!isBuiltInAgentEffortRequest(request)) return wire
    return when (target.reasoning) {
        ReasoningPreference.CLIENT, ReasoningPreference.INHERIT -> wire ?: if (supportedDefault) "medium" else null
        ReasoningPreference.XHIGH -> if (supportsExtra) "xhigh" else wire
        ReasoningPreference.MAX -> if (supportsMax) "max" else if (supportsExtra) "xhigh" else wire
        else -> wire
    }
}
