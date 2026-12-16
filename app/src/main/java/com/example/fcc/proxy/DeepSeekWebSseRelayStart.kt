package com.example.fcc.proxy

import com.example.fcc.agent.DEEPSEEK_PUBLIC_PROGRESS_STREAM
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal suspend fun DeepSeekWebSseRelayState.start() {
    if (started) return
    started = true
    emitLine("event: message_start\ndata: ${messageStartJson()}\n\n")
}

private fun DeepSeekWebSseRelayState.messageStartJson(): String = buildJsonObject {
    put("type", "message_start")
    if (hideNativeThinking) put(DEEPSEEK_PUBLIC_PROGRESS_STREAM, true)
    put("message", buildJsonObject {
        put("id", msgId)
        put("type", "message")
        put("role", "assistant")
        put("model", requestedModel)
        put("content", JsonArray(emptyList()))
        put("stop_reason", kotlinx.serialization.json.JsonNull)
        put("stop_sequence", kotlinx.serialization.json.JsonNull)
        put("usage", buildJsonObject {
            put("input_tokens", 0)
            put("output_tokens", 0)
        })
    })
}.toString()
