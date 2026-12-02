package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.util.UUID

internal fun convertAssistantMessage(contentEl: JsonArray): JsonObject {
    val textBuf = StringBuilder()
    val reasoningBuf = StringBuilder()
    val toolCalls = mutableListOf<JsonObject>()
    for (blockEl in contentEl) {
        val block = blockEl as? JsonObject ?: continue
        when (block["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
            "text" -> textBuf.append(block["text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
            "thinking" -> reasoningBuf.append(block["thinking"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
            "tool_use" -> {
                val id = block["id"]?.jsonPrimitiveOrNull()?.contentOrNull
                    ?: "call_${UUID.randomUUID().toString().take(8)}"
                val name = block["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool"
                val args = block["input"]?.toString() ?: "{}"
                toolCalls += buildJsonObject {
                    put("id", id)
                    put("type", "function")
                    put("function", buildJsonObject {
                        put("name", name)
                        put("arguments", args)
                    })
                }
            }
        }
    }
    return buildJsonObject {
        put("role", "assistant")
        if (textBuf.isNotEmpty() || toolCalls.isEmpty()) {
            put("content", textBuf.toString())
        } else {
            put("content", JsonNull)
        }
        if (reasoningBuf.isNotEmpty()) {
            put("reasoning_content", reasoningBuf.toString())
        }
        if (toolCalls.isNotEmpty()) {
            put("tool_calls", JsonArray(toolCalls))
        }
    }
}
