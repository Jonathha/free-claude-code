package com.example.fcc.proxy

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

internal fun codexSseToAnthropicResponseImpl(rawSse: String, requestedModel: String): JsonObject {
    val acc = CodexSseAccumulator()
    acc.consume(rawSse)
    val blocks = acc.buildAnthropicBlocks()
    val stopReason = if (acc.completedToolCalls.isNotEmpty()) "tool_use" else "end_turn"
    return buildJsonObject {
        put("id", "msg_${UUID.randomUUID().toString().take(16)}")
        put("type", "message")
        put("role", "assistant")
        put("model", requestedModel)
        put("content", JsonArray(blocks))
        put("stop_reason", stopReason)
        put("stop_sequence", JsonNull)
        put("usage", buildJsonObject {
            put("input_tokens", acc.inTok)
            put("output_tokens", acc.outTok)
        })
    }
}
