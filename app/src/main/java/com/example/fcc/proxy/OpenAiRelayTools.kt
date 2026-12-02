package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import java.util.UUID

internal suspend fun OpenAiSseAnthropicRelay.handleToolCalls(delta: JsonObject) {
    val toolCalls = delta["tool_calls"] as? JsonArray
    toolCalls?.forEach { tcEl ->
        val tc = tcEl as? JsonObject ?: return@forEach
        val tcIdx = tc["index"]?.jsonPrimitiveOrNull()?.intOrNull ?: 0
        val mappedBlock = toolIndexMap[tcIdx]
        if (mappedBlock == null) {
            closeCurrentBlock()
            blockIdx++
            currentKind = "tool_use"
            toolIndexMap[tcIdx] = blockIdx
            val fn = tc["function"] as? JsonObject
            val id = tc["id"]?.jsonPrimitiveOrNull()?.contentOrNull
                ?: "toolu_${UUID.randomUUID().toString().take(8)}"
            val name = fn?.get("name")?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool"
            emitLine("event: content_block_start\ndata: ${
                buildJsonObject {
                    put("type", "content_block_start")
                    put("index", blockIdx)
                    put("content_block", buildJsonObject {
                        put("type", "tool_use")
                        put("id", id)
                        put("name", name)
                        put("input", buildJsonObject {})
                    })
                }
            }\n\n")
        }
        val argsChunk = (tc["function"] as? JsonObject)?.get("arguments")
            ?.jsonPrimitiveOrNull()?.contentOrNull
        if (!argsChunk.isNullOrEmpty()) {
            emitLine("event: content_block_delta\ndata: ${
                buildJsonObject {
                    put("type", "content_block_delta")
                    put("index", toolIndexMap[tcIdx] ?: blockIdx)
                    put("delta", buildJsonObject {
                        put("type", "input_json_delta")
                        put("partial_json", argsChunk)
                    })
                }
            }\n\n")
        }
    }
}
