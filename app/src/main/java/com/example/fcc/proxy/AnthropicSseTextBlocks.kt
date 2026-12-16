package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal fun emitAnthropicSseThinking(w: AnthropicSseWriter, idx: Int, block: JsonObject) {
    w.event("content_block_start", buildJsonObject {
        put("type", "content_block_start")
        put("index", idx)
        put("content_block", buildJsonObject {
            put("type", "thinking")
            put("thinking", "")
        })
    })
    w.event("content_block_delta", buildJsonObject {
        put("type", "content_block_delta")
        put("index", idx)
        put("delta", buildJsonObject {
            put("type", "thinking_delta")
            put("thinking", block["thinking"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
        })
    })
}

internal fun emitAnthropicSseText(w: AnthropicSseWriter, idx: Int, block: JsonObject) {
    w.event("content_block_start", buildJsonObject {
        put("type", "content_block_start")
        put("index", idx)
        put("content_block", buildJsonObject {
            put("type", "text")
            put("text", "")
        })
    })
    w.event("content_block_delta", buildJsonObject {
        put("type", "content_block_delta")
        put("index", idx)
        put("delta", buildJsonObject {
            put("type", "text_delta")
            put("text", block["text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
        })
    })
}
