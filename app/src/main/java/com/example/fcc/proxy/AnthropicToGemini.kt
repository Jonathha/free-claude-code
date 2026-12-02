package com.example.fcc.proxy

import com.example.fcc.model.ModelTarget
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun anthropicToGeminiImpl(req: JsonObject, target: ModelTarget): JsonObject {
    val out = linkedMapOf<String, JsonElement>()
    val sysText = extractAnthropicSystemText(req["system"])
    if (sysText.isNotBlank()) {
        out["systemInstruction"] = buildJsonObject {
            put("parts", buildJsonArray {
                add(buildJsonObject { put("text", sysText) })
            })
        }
    }

    val contents = convertAnthropicContents(req)
    out["contents"] = JsonArray(contents)

    applyGeminiTools(out, req)
    applyGeminiGenerationConfig(out, req, target)
    return JsonObject(out)
}
