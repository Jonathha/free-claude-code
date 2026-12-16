package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal fun extractAnthropicSystemText(el: JsonElement?): String {
    return when (el) {
        null, is JsonNull -> ""
        is JsonPrimitive -> el.contentOrNull.orEmpty()
        is JsonArray -> el.mapNotNull { item ->
            when (item) {
                is JsonPrimitive -> item.contentOrNull
                is JsonObject -> item["text"]?.jsonPrimitiveOrNull()?.contentOrNull
                else -> null
            }
        }.joinToString("\n")
        is JsonObject -> el["text"]?.jsonPrimitiveOrNull()?.contentOrNull ?: el.toString()
    }
}
