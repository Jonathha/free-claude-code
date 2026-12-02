package com.example.fcc.proxy

import com.example.fcc.model.ModelTarget
import com.example.fcc.model.ReasoningPreference
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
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
    val effort = resolveEffortString(target.reasoning, originalReq)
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
