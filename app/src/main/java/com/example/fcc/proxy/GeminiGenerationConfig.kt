package com.example.fcc.proxy

import com.example.fcc.model.ModelTarget
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

internal fun applyGeminiGenerationConfig(
    out: MutableMap<String, JsonElement>,
    req: JsonObject,
    target: ModelTarget,
) {
    val genCfg = linkedMapOf<String, JsonElement>()
    req["max_tokens"]?.jsonPrimitiveOrNull()?.intOrNull?.let { genCfg["maxOutputTokens"] = JsonPrimitive(it) }
    req["temperature"]?.jsonPrimitiveOrNull()?.doubleOrNull?.let { genCfg["temperature"] = JsonPrimitive(it) }
    req["top_p"]?.jsonPrimitiveOrNull()?.doubleOrNull?.let { genCfg["topP"] = JsonPrimitive(it) }
    (req["stop_sequences"] as? JsonArray)?.takeIf { it.isNotEmpty() }?.let { genCfg["stopSequences"] = it }

    val model = target.modelId.lowercase()
    val gemini25 = model.startsWith("gemini-2.5-") &&
        (model.contains("flash") || model.contains("pro")) &&
        listOf("image", "tts", "audio", "live").none { model.contains(it) }
    val gemini3 = (model.startsWith("gemini-3-") || model.startsWith("gemini-3.1-")) &&
        (model.contains("flash") || model.contains("pro")) &&
        listOf("image", "tts", "audio", "live").none { model.contains(it) }
    val agent = isBuiltInAgentEffortRequest(req)
    val effort = agentNativeEffort(target, req, gemini25 || gemini3, gemini25, gemini25)
    if (agent && gemini3 && effort != null) {
        val flash = model.contains("flash")
        val level = when (effort) {
            "off" -> if (flash) "MINIMAL" else "LOW"
            "low" -> "LOW"
            "medium" -> if (flash || model.startsWith("gemini-3.1-pro")) "MEDIUM" else "HIGH"
            else -> "HIGH"
        }
        if (effort != "off") {
            val output = req["max_tokens"]?.jsonPrimitiveOrNull()?.intOrNull ?: 8192
            val headroom = when (level) { "LOW" -> 4096; "MEDIUM" -> 8192; else -> 16384 }
            genCfg["maxOutputTokens"] = JsonPrimitive((output.toLong() + headroom).coerceAtMost(65536L).toInt())
        }
        genCfg["thinkingConfig"] = buildJsonObject {
            put("thinkingLevel", level)
            put("includeThoughts", effort != "off")
        }
    } else if (effort == "off") {
        genCfg["thinkingConfig"] = buildJsonObject {
            put("thinkingBudget", if (agent && gemini25 && model.contains("pro")) 128 else 0)
        }
    } else if (effort != null) {
        val budget = when (effort) {
            "low" -> 2048
            "medium" -> 8192
            "xhigh" -> 20480
            "max" -> 24576
            else -> 16384
        }
        if (agent && gemini25) {
            val output = req["max_tokens"]?.jsonPrimitiveOrNull()?.intOrNull ?: 8192
            genCfg["maxOutputTokens"] = JsonPrimitive((output.toLong() + budget).coerceAtMost(65536L).toInt())
        }
        genCfg["thinkingConfig"] = buildJsonObject {
            put("thinkingBudget", budget)
            put("includeThoughts", true)
        }
    }
    if (genCfg.isNotEmpty()) {
        out["generationConfig"] = JsonObject(genCfg)
    }
}
