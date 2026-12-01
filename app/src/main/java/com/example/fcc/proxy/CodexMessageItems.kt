package com.example.fcc.proxy

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal fun convertMessageToCodexItems(
    role: String,
    msg: JsonObject,
    inputItems: MutableList<JsonElement>,
) {
    val textType = if (role == "assistant") "output_text" else "input_text"
    val parts = mutableListOf<JsonElement>()
    var emittedStructuredItem = false

    fun flushMessageParts() {
        if (parts.isNotEmpty()) {
            inputItems += buildJsonObject {
                put("type", "message")
                put("role", role)
                put("content", JsonArray(parts.toList()))
            }
            parts.clear()
            emittedStructuredItem = true
        }
    }

    when (val contentEl = msg["content"]) {
        is JsonPrimitive -> {
            val text = contentEl.contentOrNull.orEmpty()
            if (text.isNotEmpty()) parts += codexTextPart(textType, text)
        }
        is JsonArray -> for (blockEl in contentEl) {
            val block = blockEl as? JsonObject ?: continue
            if (appendCodexBlock(block, role, textType, parts, inputItems) { flushMessageParts() }) {
                emittedStructuredItem = true
            }
        }
        else -> {
            val text = extractAnthropicSystemText(contentEl)
            if (text.isNotEmpty()) parts += codexTextPart(textType, text)
        }
    }
    flushMessageParts()
    if (!emittedStructuredItem) {
        inputItems += buildJsonObject {
            put("type", "message")
            put("role", role)
            put("content", buildJsonArray {
                add(buildJsonObject {
                    put("type", textType)
                    put("text", "")
                })
            })
        }
    }
}
