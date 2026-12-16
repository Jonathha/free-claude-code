package com.example.fcc.proxy

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun anthropicSseMessageStart(msgId: String, model: String, inTok: Int): JsonObject =
    buildJsonObject {
        put("type", "message_start")
        put("message", buildJsonObject {
            put("id", msgId)
            put("type", "message")
            put("role", "assistant")
            put("model", model)
            put("content", JsonArray(emptyList()))
            put("stop_reason", JsonNull)
            put("stop_sequence", JsonNull)
            put("usage", buildJsonObject {
                put("input_tokens", inTok)
                put("output_tokens", 0)
            })
        })
    }

internal fun anthropicSseMessageDelta(stopReason: String, outTok: Int): JsonObject =
    buildJsonObject {
        put("type", "message_delta")
        put("delta", buildJsonObject {
            put("stop_reason", stopReason)
            put("stop_sequence", JsonNull)
        })
        put("usage", buildJsonObject { put("output_tokens", outTok) })
    }
