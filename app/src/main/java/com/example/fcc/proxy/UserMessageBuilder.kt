package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal fun buildUserMessage(parts: List<JsonElement>): JsonObject {
    return if (parts.size == 1) {
        val single = parts.first() as? JsonObject
        if (single?.get("type")?.jsonPrimitiveOrNull()?.contentOrNull == "text") {
            buildJsonObject {
                put("role", "user")
                put("content", single["text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
            }
        } else {
            buildJsonObject {
                put("role", "user")
                put("content", JsonArray(parts))
            }
        }
    } else {
        buildJsonObject {
            put("role", "user")
            put("content", JsonArray(parts))
        }
    }
}
