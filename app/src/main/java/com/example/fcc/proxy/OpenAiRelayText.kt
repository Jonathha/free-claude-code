package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal suspend fun OpenAiSseAnthropicRelay.handleTextDelta(delta: JsonObject) {
    val text = delta["content"]?.jsonPrimitiveOrNull()?.contentOrNull
    if (!text.isNullOrEmpty()) {
        if (currentKind != "text") {
            closeCurrentBlock()
            blockIdx++
            currentKind = "text"
            emitLine("event: content_block_start\ndata: ${
                buildJsonObject {
                    put("type", "content_block_start")
                    put("index", blockIdx)
                    put("content_block", buildJsonObject { put("type", "text"); put("text", "") })
                }
            }\n\n")
        }
        emitLine("event: content_block_delta\ndata: ${
            buildJsonObject {
                put("type", "content_block_delta")
                put("index", blockIdx)
                put("delta", buildJsonObject { put("type", "text_delta"); put("text", text) })
            }
        }\n\n")
    }
}
