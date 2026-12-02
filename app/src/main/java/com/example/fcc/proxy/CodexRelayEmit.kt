package com.example.fcc.proxy

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal suspend fun CodexSseAnthropicRelay.emitCodexToolStart(callId: String, name: String) {
    emitLine("event: content_block_start\ndata: ${
        buildJsonObject {
            put("type", "content_block_start")
            put("index", blockIdx)
            put("content_block", buildJsonObject {
                put("type", "tool_use")
                put("id", callId)
                put("name", name)
                put("input", buildJsonObject {})
            })
        }
    }\n\n")
}

internal suspend fun CodexSseAnthropicRelay.emitCodexArgsDelta(index: Int, args: String) {
    emitLine("event: content_block_delta\ndata: ${
        buildJsonObject {
            put("type", "content_block_delta")
            put("index", index)
            put("delta", buildJsonObject {
                put("type", "input_json_delta")
                put("partial_json", args)
            })
        }
    }\n\n")
}

internal suspend fun CodexSseAnthropicRelay.emitCodexTextDeltaText(text: String) {
    emitLine("event: content_block_delta\ndata: ${
        buildJsonObject {
            put("type", "content_block_delta")
            put("index", blockIdx)
            put("delta", buildJsonObject {
                put("type", "text_delta")
                put("text", text)
            })
        }
    }\n\n")
}
