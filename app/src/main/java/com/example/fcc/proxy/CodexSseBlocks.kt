package com.example.fcc.proxy

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun CodexSseAccumulator.buildAnthropicBlocks(): List<JsonElement> {
    val blocks = mutableListOf<JsonElement>()
    if (thinkBuf.isNotEmpty()) {
        blocks += buildJsonObject {
            put("type", "thinking")
            put("thinking", thinkBuf.toString())
        }
    }
    if (textBuf.isNotEmpty() || completedToolCalls.isEmpty()) {
        blocks += buildJsonObject {
            put("type", "text")
            put("text", textBuf.toString())
        }
    }
    completedToolCalls.forEach { (callId, name, argsRaw) ->
        val parsedInput = runCatching { WireTranslators.json.parseToJsonElement(argsRaw) }
            .getOrElse { buildJsonObject {} }
        blocks += buildJsonObject {
            put("type", "tool_use")
            put("id", callId)
            put("name", name)
            put("input", parsedInput)
        }
    }
    return blocks
}
