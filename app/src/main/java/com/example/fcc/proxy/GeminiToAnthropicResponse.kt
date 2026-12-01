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

internal fun geminiToAnthropicResponseImpl(
    gemResp: JsonObject,
    requestedModel: String,
): JsonObject {
    val candidate = gemResp["candidates"]?.jsonArray?.firstOrNull() as? JsonObject
    val parts = (candidate?.get("content") as? JsonObject)?.get("parts") as? JsonArray
    val (contentBlocks, hasToolUse) = geminiContentBlocks(parts)

    val finishReason = candidate?.get("finishReason")?.jsonPrimitiveOrNull()?.contentOrNull
    val stopReason = when {
        hasToolUse -> "tool_use"
        finishReason == "MAX_TOKENS" -> "max_tokens"
        else -> "end_turn"
    }
    val usage = gemResp["usageMetadata"] as? JsonObject
    val inTokens = usage?.get("promptTokenCount")?.jsonPrimitiveOrNull()?.intOrNull ?: 0
    val outTokens = usage?.get("candidatesTokenCount")?.jsonPrimitiveOrNull()?.intOrNull ?: 0

    return buildJsonObject {
        put("id", "msg_${UUID.randomUUID().toString().take(16)}")
        put("type", "message")
        put("role", "assistant")
        put("model", requestedModel)
        put("content", JsonArray(contentBlocks))
        put("stop_reason", stopReason)
        put("stop_sequence", JsonNull)
        put("usage", buildJsonObject {
            put("input_tokens", inTokens)
            put("output_tokens", outTokens)
        })
    }
}
