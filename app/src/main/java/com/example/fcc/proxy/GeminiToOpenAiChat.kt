package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.util.UUID

internal fun geminiToOpenAiChatResponseImpl(
    gemResp: JsonObject,
    requestedModel: String,
): JsonObject {
    val anth = geminiToAnthropicResponseImpl(gemResp, requestedModel)
    val contentBlocks = anth["content"]?.jsonArray.orEmpty()
    val text = joinBlockText(contentBlocks)
    val reasoning = joinBlockThinking(contentBlocks)
    val toolCalls = mapBlockToolCalls(contentBlocks)
    val usage = anth["usage"]?.jsonObject
    return buildJsonObject {
        put("id", "chatcmpl_${UUID.randomUUID().toString().take(16)}")
        put("object", "chat.completion")
        put("created", System.currentTimeMillis() / 1000L)
        put("model", requestedModel)
        put("choices", buildJsonArray {
            add(buildJsonObject {
                put("index", 0)
                put("message", buildJsonObject {
                    put("role", "assistant")
                    put("content", text)
                    if (reasoning.isNotBlank()) put("reasoning_content", reasoning)
                    if (toolCalls.isNotEmpty()) put("tool_calls", JsonArray(toolCalls))
                })
                put("finish_reason", if (toolCalls.isNotEmpty()) "tool_calls" else "stop")
            })
        })
        put("usage", buildJsonObject {
            put("prompt_tokens", usage?.get("input_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0)
            put("completion_tokens", usage?.get("output_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0)
            put("total_tokens", (usage?.get("input_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0) +
                (usage?.get("output_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0))
        })
    }
}
