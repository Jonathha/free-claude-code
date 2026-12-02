package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.util.UUID

internal fun codexTextPart(textType: String, text: String): JsonObject = buildJsonObject {
    put("type", textType)
    put("text", text)
}

internal fun appendCodexBlock(
    block: JsonObject,
    role: String,
    textType: String,
    parts: MutableList<JsonElement>,
    inputItems: MutableList<JsonElement>,
    flush: () -> Unit,
): Boolean {
    when (block["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
        "text" -> {
            val text = block["text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
            if (text.isNotEmpty()) parts += codexTextPart(textType, text)
        }
        "image" -> if (role != "assistant") appendCodexImage(block, parts)
        "tool_use" -> {
            flush()
            val callId = block["id"]?.jsonPrimitiveOrNull()?.contentOrNull
                ?: "call_${UUID.randomUUID().toString().take(8)}"
            inputItems += buildJsonObject {
                put("type", "function_call")
                put("call_id", callId)
                put("name", block["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool")
                put("arguments", block["input"]?.toString() ?: "{}")
            }
            return true
        }
        "tool_result" -> {
            flush()
            inputItems += buildJsonObject {
                put("type", "function_call_output")
                put("call_id", block["tool_use_id"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
                put("output", extractAnthropicSystemText(block["content"]))
            }
            return true
        }
    }
    return false
}
