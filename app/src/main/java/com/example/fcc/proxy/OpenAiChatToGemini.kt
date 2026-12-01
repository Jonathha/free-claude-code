package com.example.fcc.proxy

import com.example.fcc.model.ModelTarget
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal fun openAiChatToGeminiImpl(req: JsonObject, target: ModelTarget): JsonObject {
    val anthropicSynthetic = buildJsonObject {
        put("model", req["model"]?.jsonPrimitiveOrNull()?.contentOrNull ?: target.fullRef)
        val msgs = req["messages"] as? JsonArray ?: JsonArray(emptyList())
        val systemParts = mutableListOf<String>()
        val converted = mutableListOf<JsonElement>()
        for (mEl in msgs) {
            val m = mEl as? JsonObject ?: continue
            val role = m["role"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "user"
            if (role == "system" || role == "developer") {
                systemParts += extractAnthropicSystemText(m["content"])
            } else {
                converted += m
            }
        }
        if (systemParts.isNotEmpty()) put("system", systemParts.joinToString("\n\n"))
        put("messages", JsonArray(converted))
        req["max_tokens"]?.let { put("max_tokens", it) }
        req["temperature"]?.let { put("temperature", it) }
        req["top_p"]?.let { put("top_p", it) }
    }
    return anthropicToGeminiImpl(anthropicSynthetic, target)
}
