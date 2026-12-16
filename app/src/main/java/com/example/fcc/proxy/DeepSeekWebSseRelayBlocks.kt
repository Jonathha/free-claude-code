package com.example.fcc.proxy

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

internal suspend fun DeepSeekWebSseRelayState.emitTerminalCall(name: String, args: JsonObject) {
    blockIdx++
    activeKind = "tool_use"
    val startJson = buildJsonObject {
        put("type", "content_block_start")
        put("index", blockIdx)
        put("content_block", buildJsonObject {
            put("type", "tool_use")
            put("id", "toolu_${UUID.randomUUID()}")
            put("name", name)
            put("input", buildJsonObject {})
        })
    }
    emitLine("event: content_block_start\ndata: $startJson\n\n")
    val deltaJson = buildJsonObject {
        put("type", "content_block_delta")
        put("index", blockIdx)
        put("delta", buildJsonObject {
            put("type", "input_json_delta")
            put("partial_json", args.toString())
        })
    }
    emitLine("event: content_block_delta\ndata: $deltaJson\n\n")
    emitBlockStop()
}

internal suspend fun DeepSeekWebSseRelayState.emitBlockStop() {
    val stopJson = buildJsonObject {
        put("type", "content_block_stop")
        put("index", blockIdx)
    }
    emitLine("event: content_block_stop\ndata: $stopJson\n\n")
    activeKind = null
}
