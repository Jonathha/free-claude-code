package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray

internal fun countAnthropicTokensImpl(req: JsonObject): Int {
    var chars = 0
    req["system"]?.let { sys ->
        chars += extractTextLength(sys)
    }
    req["messages"]?.jsonArray?.forEach { msg ->
        chars += extractTextLength(msg)
    }
    req["tools"]?.jsonArray?.forEach { tool ->
        chars += tool.toString().length
    }
    return (chars / 4).coerceAtLeast(1)
}

internal fun extractTextLength(element: JsonElement): Int {
    return when (element) {
        is JsonPrimitive -> element.contentOrNull?.length ?: 0
        is JsonArray -> element.sumOf { extractTextLength(it) }
        is JsonObject -> {
            var sum = 0
            element.forEach { (k, v) ->
                sum += when (k) {
                    "text", "thinking", "name" -> v.jsonPrimitiveOrNull()?.contentOrNull?.length ?: 0
                    "input", "content" -> if (v is JsonObject || v is JsonArray) v.toString().length else extractTextLength(v)
                    "source" -> 0
                    else -> if (v is JsonArray || v is JsonObject) extractTextLength(v) else 0
                }
            }
            sum
        }
    }
}
