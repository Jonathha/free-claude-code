package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.put
import java.util.UUID

internal fun openAiChatToAnthropicResponseImpl(
    openAiResp: JsonObject,
    requestedModel: String,
): JsonObject {
    val choice = openAiResp["choices"]?.jsonArray?.firstOrNull() as? JsonObject
    val message = choice?.get("message") as? JsonObject
    val contentBlocks = openAiContentBlocks(message)
    val toolCalls = message?.get("tool_calls") as? JsonArray

    val finishReason = choice?.get("finish_reason")?.jsonPrimitiveOrNull()?.contentOrNull
    val stopReason = when (finishReason) {
        "tool_calls" -> "tool_use"
        "length" -> "max_tokens"
        else -> if (!toolCalls.isNullOrEmpty()) "tool_use" else "end_turn"
    }

    val usage = openAiResp["usage"] as? JsonObject
    val inputTokens = usage?.get("prompt_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0
    val outputTokens = usage?.get("completion_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0

    return buildJsonObject {
        put("id", openAiResp["id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "msg_${UUID.randomUUID().toString().take(16)}")
        put("type", "message")
        put("role", "assistant")
        put("model", requestedModel)
        put("content", JsonArray(contentBlocks))
        put("stop_reason", stopReason)
        put("stop_sequence", JsonNull)
        put("usage", buildJsonObject {
            put("input_tokens", inputTokens)
            put("output_tokens", outputTokens)
        })
    }
}
