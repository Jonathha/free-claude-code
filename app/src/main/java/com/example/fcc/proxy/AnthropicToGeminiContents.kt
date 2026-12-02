package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

internal fun convertAnthropicContents(req: JsonObject): List<JsonElement> {
    val idToName = mutableMapOf<String, String>()
    val contents = mutableListOf<JsonElement>()
    req["messages"]?.jsonArray?.forEach { msgEl ->
        val msg = msgEl.jsonObject
        val role = if (msg["role"]?.jsonPrimitiveOrNull()?.contentOrNull == "assistant") "model" else "user"
        val parts = convertMessageParts(msg["content"], idToName)
        if (parts.isNotEmpty()) {
            contents += buildJsonObject {
                put("role", role)
                put("parts", JsonArray(parts))
            }
        }
    }
    return contents
}
