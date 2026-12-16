package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal fun convertMessageParts(
    contentEl: JsonElement?,
    idToName: MutableMap<String, String>,
): List<JsonElement> {
    val parts = mutableListOf<JsonElement>()
    if (contentEl is JsonPrimitive) {
        parts += buildJsonObject { put("text", contentEl.contentOrNull.orEmpty()) }
    } else if (contentEl is JsonArray) {
        for (blockEl in contentEl) {
            val block = blockEl as? JsonObject ?: continue
            when (block["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
                "text" -> parts += buildJsonObject {
                    put("text", block["text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
                }
                "image" -> appendGeminiImagePart(block, parts)
                "tool_use" -> {
                    val id = block["id"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                    val name = block["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool"
                    if (id.isNotBlank()) idToName[id] = name
                    val sig = WireTranslators.getGeminiThoughtSignature(id)
                    parts += buildJsonObject {
                        put("functionCall", buildJsonObject {
                            put("name", name)
                            put("args", block["input"] ?: buildJsonObject {})
                        })
                        if (!sig.isNullOrBlank()) put("thoughtSignature", sig)
                    }
                }
                "tool_result" -> {
                    val toolUseId = block["tool_use_id"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                    val name = idToName[toolUseId] ?: "tool"
                    val resultText = extractAnthropicSystemText(block["content"])
                    parts += buildJsonObject {
                        put("functionResponse", buildJsonObject {
                            put("name", name)
                            put("response", buildJsonObject { put("result", resultText) })
                        })
                    }
                }
            }
        }
    }
    return parts
}
