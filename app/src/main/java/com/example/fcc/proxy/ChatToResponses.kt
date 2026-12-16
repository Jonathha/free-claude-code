package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.put
import java.util.UUID

internal fun openAiChatToResponsesImpl(chatResp: JsonObject, requestedModel: String): JsonObject {
    val choice = chatResp["choices"]?.jsonArray?.firstOrNull() as? JsonObject
    val msg = choice?.get("message") as? JsonObject
    val output = mutableListOf<JsonElement>()
    val text = msg?.get("content")?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
    if (text.isNotEmpty()) {
        output += buildJsonObject {
            put("id", "msg_${UUID.randomUUID().toString().take(12)}")
            put("type", "message")
            put("status", "completed")
            put("role", "assistant")
            put("content", kotlinx.serialization.json.buildJsonArray {
                add(buildJsonObject {
                    put("type", "output_text")
                    put("text", text)
                })
            })
        }
    }
    output += chatToolCallsToResponseItems(msg)
    val usage = chatResp["usage"] as? JsonObject
    val inTok = usage?.get("prompt_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0
    val outTok = usage?.get("completion_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0
    return buildJsonObject {
        put("id", "resp_${UUID.randomUUID().toString().take(16)}")
        put("object", "response")
        put("created_at", System.currentTimeMillis() / 1000L)
        put("status", "completed")
        put("model", requestedModel)
        put("output", JsonArray(output))
        put("output_text", text)
        put("usage", buildJsonObject {
            put("input_tokens", inTok)
            put("output_tokens", outTok)
            put("total_tokens", inTok + outTok)
        })
    }
}
