package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.util.UUID

internal suspend fun GeminiSseAnthropicRelay.handleGeminiFunctionCall(
    fn: JsonObject,
    p: JsonObject,
) {
    stopReason = "tool_use"
    if (blockIdx >= 0) emitGeminiBlockStop()
    blockIdx++
    activeKind = null
    val toolId = "toolu_${UUID.randomUUID().toString().take(8)}"
    WireTranslators.recordGeminiThoughtSignature(
        toolId,
        p["thoughtSignature"]?.jsonPrimitiveOrNull()?.contentOrNull,
    )
    emitLine("event: content_block_start\ndata: ${
        buildJsonObject {
            put("type", "content_block_start")
            put("index", blockIdx)
            put("content_block", buildJsonObject {
                put("type", "tool_use")
                put("id", toolId)
                put("name", fn["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool")
                put("input", buildJsonObject {})
            })
        }
    }\n\n")
    emitLine("event: content_block_delta\ndata: ${
        buildJsonObject {
            put("type", "content_block_delta")
            put("index", blockIdx)
            put("delta", buildJsonObject {
                put("type", "input_json_delta")
                put("partial_json", fn["args"]?.toString() ?: "{}")
            })
        }
    }\n\n")
    emitLine("event: content_block_stop\ndata: ${
        buildJsonObject { put("type", "content_block_stop"); put("index", blockIdx) }
    }\n\n")
}
