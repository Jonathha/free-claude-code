package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.util.UUID

internal fun anthropicToOpenAiChatFromAnthropicResponseImpl(
    anthResp: JsonObject,
    requestedModel: String,
): JsonObject {
    val contentBlocks = anthResp["content"]?.jsonArray.orEmpty()
    val text = joinBlockText(contentBlocks)
    val toolCalls = mapBlockToolCalls(contentBlocks)
    val usage = anthResp["usage"]?.jsonObject
    val inTok = usage?.get("input_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0
    val outTok = usage?.get("output_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0
    return buildJsonObject {
        put("id", anthResp["id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "chatcmpl_${UUID.randomUUID().toString().take(12)}")
        put("object", "chat.completion")
        put("created", System.currentTimeMillis() / 1000L)
        put("model", requestedModel)
        put("choices", buildJsonArray {
            add(buildJsonObject {
                put("index", 0)
                put("message", buildJsonObject {
                    put("role", "assistant")
                    put("content", text)
                    if (toolCalls.isNotEmpty()) put("tool_calls", JsonArray(toolCalls))
                })
                put("finish_reason", if (toolCalls.isNotEmpty()) "tool_calls" else "stop")
            })
        })
        put("usage", buildJsonObject {
            put("prompt_tokens", inTok)
            put("completion_tokens", outTok)
            put("total_tokens", inTok + outTok)
        })
    }
}
