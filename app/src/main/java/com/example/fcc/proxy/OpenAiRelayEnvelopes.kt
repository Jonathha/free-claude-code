package com.example.fcc.proxy

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun OpenAiSseAnthropicRelay.messageStartEnvelope(): JsonObject = buildJsonObject {
    put("type", "message_start")
    put("message", buildJsonObject {
        put("id", msgId)
        put("type", "message")
        put("role", "assistant")
        put("model", requestedModel)
        put("content", JsonArray(emptyList()))
        put("usage", buildJsonObject { put("input_tokens", 0); put("output_tokens", 0) })
    })
}

internal suspend fun OpenAiSseAnthropicRelay.closeCurrentBlock() {
    if (blockIdx >= 0 && currentKind != null) {
        emitLine("event: content_block_stop\ndata: ${
            buildJsonObject { put("type", "content_block_stop"); put("index", blockIdx) }
        }\n\n")
        currentKind = null
    }
}

internal suspend fun OpenAiSseAnthropicRelay.finishOpenAiRelay() {
    if (blockIdx < 0) {
        blockIdx = 0
        currentKind = "text"
        emitLine("event: content_block_start\ndata: ${
            buildJsonObject {
                put("type", "content_block_start")
                put("index", 0)
                put("content_block", buildJsonObject { put("type", "text"); put("text", "") })
            }
        }\n\n")
    }
    closeCurrentBlock()
    emitLine("event: message_delta\ndata: ${
        buildJsonObject {
            put("type", "message_delta")
            put("delta", buildJsonObject { put("stop_reason", stopReason) })
            put("usage", buildJsonObject { put("output_tokens", outTokens) })
        }
    }\n\n")
    emitLine("event: message_stop\ndata: ${buildJsonObject { put("type", "message_stop") }}\n\n")
}
