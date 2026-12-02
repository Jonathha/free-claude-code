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

    val effort = resolveEffortString(target.reasoning, req)
    if (effort == "off") {
        genCfg["thinkingConfig"] = buildJsonObject { put("thinkingBudget", 0) }
    } else if (effort != null) {
        val budget = when (effort) {
            "low" -> 2048
            "medium" -> 8192
            else -> 16384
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
