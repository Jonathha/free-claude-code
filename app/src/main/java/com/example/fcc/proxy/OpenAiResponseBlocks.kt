package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.util.UUID

internal fun openAiContentBlocks(message: JsonObject?): MutableList<JsonElement> {
    val contentBlocks = mutableListOf<JsonElement>()

    val reasoning = message?.get("reasoning_content")?.jsonPrimitiveOrNull()?.contentOrNull
        ?: message?.get("reasoning")?.jsonPrimitiveOrNull()?.contentOrNull
    if (!reasoning.isNullOrEmpty()) {
        contentBlocks += buildJsonObject {
            put("type", "thinking")
            put("thinking", reasoning)
        }
    }

    val text = message?.get("content")?.jsonPrimitiveOrNull()?.contentOrNull
    if (!text.isNullOrEmpty()) {
        contentBlocks += buildJsonObject {
            put("type", "text")
            put("text", text)
        }
    }

    val toolCalls = message?.get("tool_calls") as? JsonArray
    toolCalls?.forEach { tcEl ->
        val tc = tcEl as? JsonObject ?: return@forEach
        val fn = tc["function"] as? JsonObject ?: return@forEach
        val argsRaw = fn["arguments"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "{}"
        val parsedInput = runCatching { WireTranslators.json.parseToJsonElement(argsRaw) }
            .getOrElse { buildJsonObject {} }
        contentBlocks += buildJsonObject {
            put("type", "tool_use")
            put("id", tc["id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "toolu_${UUID.randomUUID().toString().take(12)}")
            put("name", fn["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool")
            put("input", parsedInput)
        }
    }

    if (contentBlocks.isEmpty()) {
        contentBlocks += buildJsonObject {
            put("type", "text")
            put("text", "")
        }
    }
    return contentBlocks
}
