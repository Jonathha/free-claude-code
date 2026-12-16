package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal fun convertUserContent(contentEl: JsonArray): List<JsonElement> {
    val out = mutableListOf<JsonElement>()
    val userParts = mutableListOf<JsonElement>()
    for (blockEl in contentEl) {
        val block = blockEl as? JsonObject ?: continue
        when (block["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
            "text" -> {
                userParts += buildJsonObject {
                    put("type", "text")
                    put("text", block["text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
                }
            }
            "image" -> {
                val src = block["source"] as? JsonObject ?: continue
                val srcType = src["type"]?.jsonPrimitiveOrNull()?.contentOrNull
                val imageUrl = if (srcType == "base64") {
                    val mime = src["media_type"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "image/png"
                    val data = src["data"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                    "data:$mime;base64,$data"
                } else {
                    src["url"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                }
                if (imageUrl.isNotBlank()) {
                    userParts += buildJsonObject {
                        put("type", "image_url")
                        put("image_url", buildJsonObject { put("url", imageUrl) })
                    }
                }
            }
            "tool_result" -> {
                if (userParts.isNotEmpty()) {
                    out += buildUserMessage(userParts)
                    userParts.clear()
                }
                val toolUseId = block["tool_use_id"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                val toolText = extractAnthropicSystemText(block["content"])
                out += buildJsonObject {
                    put("role", "tool")
                    put("tool_call_id", toolUseId)
                    put("content", toolText)
                }
            }
        }
    }
    if (userParts.isNotEmpty()) {
        out += buildUserMessage(userParts)
    }
    return out
}
