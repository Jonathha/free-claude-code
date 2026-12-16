package com.example.fcc.proxy

import com.example.fcc.model.ModelTarget
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

internal fun anthropicToOpenAiChatImpl(req: JsonObject, target: ModelTarget): JsonObject {
    val messagesOut = mutableListOf<JsonElement>()
    val sysText = extractAnthropicSystemText(req["system"])
    if (sysText.isNotBlank()) {
        messagesOut += buildJsonObject {
            put("role", "system")
            put("content", sysText)
        }
    }

    val inputMessages = req["messages"]?.jsonArray.orEmpty()
    for (msgEl in inputMessages) {
        val msg = msgEl.jsonObject
        val role = msg["role"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "user"
        val contentEl = msg["content"]
        if (contentEl is JsonPrimitive) {
            messagesOut += buildJsonObject {
                put("role", role)
                put("content", contentEl.contentOrNull.orEmpty())
            }
            continue
        }
        if (contentEl !is JsonArray) continue
        if (role == "assistant") {
            messagesOut += convertAssistantMessage(contentEl)
        } else {
            messagesOut += convertUserContent(contentEl)
        }
    }

    val out = linkedMapOf<String, JsonElement>()
    out["model"] = JsonPrimitive(target.modelId)
    out["messages"] = JsonArray(messagesOut)
    applyOpenAiChatParams(out, req, target)
    return JsonObject(out)
}
