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
): JsonObject = buildJsonObject {
    put("model", model)
    put("max_tokens", 8192)
    put("stream", true)
    put("system", systemPrompt)
    put("tools", toolsSchema)
    put("messages", JsonArray(messages))
}
