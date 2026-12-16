package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal fun emitAnthropicSseToolUse(w: AnthropicSseWriter, idx: Int, block: JsonObject) {
    w.event("content_block_start", buildJsonObject {
        put("type", "content_block_start")
        put("index", idx)
        put("content_block", buildJsonObject {
            put("type", "tool_use")
            put("id", block["id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "toolu_$idx")
            put("name", block["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool")
            put("input", buildJsonObject {})
        })
    })
    w.event("content_block_delta", buildJsonObject {
        put("type", "content_block_delta")
        put("index", idx)
        put("delta", buildJsonObject {
            put("type", "input_json_delta")
            put("partial_json", block["input"]?.toString() ?: "{}")
        })
    })
}
