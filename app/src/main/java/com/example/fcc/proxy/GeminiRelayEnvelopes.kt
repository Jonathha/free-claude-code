package com.example.fcc.proxy

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun GeminiSseAnthropicRelay.geminiMessageStart(): JsonObject = buildJsonObject {
    put("type", "message_start")
    put("message", buildJsonObject {
        put("id", msgId)
        put("type", "message")
        put("role", "assistant")
        put("model", requestedModel)
        put("content", JsonArray(emptyList()))
    })
}

internal suspend fun GeminiSseAnthropicRelay.emitGeminiBlockStop() {
    emitLine("event: content_block_stop\ndata: ${
        buildJsonObject { put("type", "content_block_stop"); put("index", blockIdx) }
    }\n\n")
}

internal suspend fun GeminiSseAnthropicRelay.emitGeminiRelayEnd() {
    emitLine("event: message_delta\ndata: ${
        buildJsonObject {
            put("type", "message_delta")
            put("delta", buildJsonObject { put("stop_reason", stopReason) })
            put("usage", buildJsonObject { put("output_tokens", outTokens) })
        }
    }\n\n")
    emitLine("event: message_stop\ndata: ${buildJsonObject { put("type", "message_stop") }}\n\n")
}
