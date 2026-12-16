package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal fun geminiContentBlocks(parts: JsonArray?): Pair<List<JsonElement>, Boolean> {
    val contentBlocks = mutableListOf<JsonElement>()
    var hasToolUse = false

    parts?.forEach { pEl ->
        val p = pEl as? JsonObject ?: return@forEach
        val isThought = p["thought"]?.jsonPrimitiveOrNull()?.booleanOrNull == true
        val text = p["text"]?.jsonPrimitiveOrNull()?.contentOrNull
        if (text != null) {
            contentBlocks += if (isThought) {
                buildJsonObject {
                    put("type", "thinking")
                    put("thinking", text)
                }
            } else {
                buildJsonObject {
                    put("type", "text")
                    put("text", text)
                }
            }
        }
        val fnCall = p["functionCall"] as? JsonObject
        if (fnCall != null) {
            hasToolUse = true
            val callId = "toolu_${java.util.UUID.randomUUID().toString().take(12)}"
            val sig = p["thoughtSignature"]?.jsonPrimitiveOrNull()?.contentOrNull
            WireTranslators.recordGeminiThoughtSignature(callId, sig)
            contentBlocks += buildJsonObject {
                put("type", "tool_use")
                put("id", callId)
                put("name", fnCall["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool")
                put("input", fnCall["args"] ?: buildJsonObject {})
            }
        }
    }

    if (contentBlocks.isEmpty()) {
        contentBlocks += buildJsonObject {
            put("type", "text")
            put("text", "")
        }
    }
    return contentBlocks to hasToolUse
}
