package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.put

internal suspend fun OpenAiSseAnthropicRelay.handleOpenAiChunk(chunk: JsonObject) {
    (chunk["usage"] as? JsonObject)?.get("completion_tokens")
        ?.jsonPrimitiveOrNull()?.intOrNull?.let { outTokens = it }
    val choice = chunk["choices"]?.jsonArray?.firstOrNull() as? JsonObject ?: return
    val finish = choice["finish_reason"]?.jsonPrimitiveOrNull()?.contentOrNull
    if (finish == "stop" || finish == "length" || finish == "tool_calls") receivedTerminalEvent = true
    else if (!finish.isNullOrBlank()) invalidFinishReason = true
    if (finish == "tool_calls") stopReason = "tool_use"
    else if (finish == "length") stopReason = "max_tokens"

    val delta = choice["delta"] as? JsonObject ?: return
    handleThinkingDelta(delta)
    handleTextDelta(delta)
    handleToolCalls(delta)
}

internal suspend fun OpenAiSseAnthropicRelay.handleThinkingDelta(delta: JsonObject) {
    val think = delta["reasoning_content"]?.jsonPrimitiveOrNull()?.contentOrNull
        ?: delta["reasoning"]?.jsonPrimitiveOrNull()?.contentOrNull
    if (!think.isNullOrEmpty()) {
        if (currentKind != "thinking") {
            closeCurrentBlock()
            blockIdx++
            currentKind = "thinking"
            emitLine("event: content_block_start\ndata: ${
                buildJsonObject {
                    put("type", "content_block_start")
                    put("index", blockIdx)
                    put("content_block", buildJsonObject { put("type", "thinking"); put("thinking", "") })
                }
            }\n\n")
        }
        emitLine("event: content_block_delta\ndata: ${
            buildJsonObject {
                put("type", "content_block_delta")
                put("index", blockIdx)
                put("delta", buildJsonObject { put("type", "thinking_delta"); put("thinking", think) })
            }
        }\n\n")
    }
}
