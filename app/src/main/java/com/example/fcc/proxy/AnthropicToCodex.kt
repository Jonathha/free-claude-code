package com.example.fcc.proxy

import com.example.fcc.model.ModelTarget
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray

internal fun anthropicToCodexResponsesImpl(req: JsonObject, target: ModelTarget): JsonObject {
    val instructions = extractAnthropicSystemText(req["system"])
        .ifBlank { "You are a helpful coding and general assistant." }
    val inputItems = mutableListOf<JsonElement>()
    req["messages"]?.jsonArray?.forEach { msgEl ->
        val msg = msgEl as? JsonObject ?: return@forEach
        val role = msg["role"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "user"
        convertMessageToCodexItems(role, msg, inputItems)
    }

    val out = linkedMapOf<String, JsonElement>()
    out["model"] = JsonPrimitive(target.modelId)
    out["instructions"] = JsonPrimitive(instructions)
    out["input"] = JsonArray(inputItems)
    out["store"] = JsonPrimitive(false)
    out["stream"] = JsonPrimitive(true)

    applyCodexTools(out, req)
    applyCodexToolChoice(out, req)
    applyCodexReasoning(out, req, target)
    return JsonObject(out)
}
