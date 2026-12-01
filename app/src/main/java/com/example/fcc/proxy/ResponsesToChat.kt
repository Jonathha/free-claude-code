package com.example.fcc.proxy

import com.example.fcc.model.ModelTarget
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

internal fun openAiResponsesToOpenAiChatImpl(req: JsonObject, target: ModelTarget): JsonObject {
    val messagesOut = mutableListOf<JsonElement>()
    req["instructions"]?.jsonPrimitiveOrNull()?.contentOrNull?.takeIf { it.isNotBlank() }?.let { instr ->
        messagesOut += buildJsonObject {
            put("role", "system")
            put("content", instr)
        }
    }
    messagesOut += convertResponsesInput(req["input"])

    val out = linkedMapOf<String, JsonElement>()
    out["model"] = JsonPrimitive(target.modelId)
    out["messages"] = JsonArray(messagesOut)
    req["max_output_tokens"]?.jsonPrimitiveOrNull()?.intOrNull?.let { out["max_tokens"] = JsonPrimitive(it) }
    req["temperature"]?.jsonPrimitiveOrNull()?.doubleOrNull?.let { out["temperature"] = JsonPrimitive(it) }
    req["top_p"]?.jsonPrimitiveOrNull()?.doubleOrNull?.let { out["top_p"] = JsonPrimitive(it) }
    req["stream"]?.jsonPrimitiveOrNull()?.booleanOrNull?.let { out["stream"] = JsonPrimitive(it) }
    applyResponsesTools(out, req)
    applyOpenAiReasoning(out, req, target)
    return JsonObject(out)
}
