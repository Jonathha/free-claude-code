package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators
import kotlinx.serialization.json.JsonObject

internal data class ParsedToolCall(
    val id: String,
    val name: String,
    val input: JsonObject,
    val stepId: String,
)

internal fun StreamActiveBlock.toParsedToolCall(): ParsedToolCall {
    val rawJson = buffer.toString().trim()
    val parsedArgs = if (rawJson.isBlank()) {
        JsonObject(emptyMap())
    } else {
        runCatching { WireTranslators.parseObject(rawJson) }.getOrElse { JsonObject(emptyMap()) }
    }
    return ParsedToolCall(id = id, name = name, input = parsedArgs, stepId = stepId)
}
