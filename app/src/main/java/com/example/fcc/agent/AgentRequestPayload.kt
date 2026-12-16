package com.example.fcc.agent

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun buildAgentRequestPayload(
    model: String,
    systemPrompt: String,
    toolsSchema: JsonArray,
    messages: List<JsonObject>,
    instructionBlocks: List<String> = emptyList(),
    deepSeekToolFormatRepair: Boolean = false,
): JsonObject = buildJsonObject {
    put("model", model)
    put("max_tokens", 8192)
    put("stream", true)
    if (deepSeekToolFormatRepair) put(DEEPSEEK_TOOL_FORMAT_REPAIR_REQUEST, true)
    if (instructionBlocks.isEmpty()) put("system", systemPrompt)
    else put("system", JsonArray((listOf(systemPrompt) + instructionBlocks).map { text ->
        buildJsonObject { put("type", "text"); put("text", text) }
    }))
    put("tools", toolsSchema)
    put("messages", JsonArray(messages))
}
