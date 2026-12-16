package com.example.fcc.proxy

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun CodexSseAnthropicRelay.codexMessageStart(): JsonObject = buildJsonObject {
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

internal suspend fun CodexSseAnthropicRelay.closeCodexBlock() {
    if (activeKind != null && blockIdx >= 0) {
        emitLine("event: content_block_stop\ndata: ${
            buildJsonObject { put("type", "content_block_stop"); put("index", blockIdx) }
        }\n\n")
        activeKind = null
        activeSummaryPart = null
    }
}

internal suspend fun CodexSseAnthropicRelay.ensureCodexBlock(kind: String) {
    if (activeKind != kind) {
        closeCodexBlock()
        blockIdx++
        activeKind = kind
        emitLine("event: content_block_start\ndata: ${
            buildJsonObject {
                put("type", "content_block_start")
                put("index", blockIdx)
                put("content_block", buildJsonObject {
                    put("type", kind)
                    put(kind, "")
                })
            }
        }\n\n")
    }
}

internal suspend fun CodexSseAnthropicRelay.emitCodexRelayEnd() {
    emitLine("event: message_delta\ndata: ${
        buildJsonObject {
            put("type", "message_delta")
            put("delta", buildJsonObject { put("stop_reason", stopReason) })
            put("usage", buildJsonObject { put("input_tokens", inTokens); put("output_tokens", outTokens) })
        }
    }\n\n")
    emitLine("event: message_stop\ndata: ${buildJsonObject { put("type", "message_stop") }}\n\n")
}
