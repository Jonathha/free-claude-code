package com.example.fcc.proxy

import com.example.fcc.model.ModelTarget
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal fun buildAnthropicMessagesRequest(
    baseUrl: String,
    sourceAsAnthropic: JsonObject,
    target: ModelTarget,
    apiKey: String,
    stream: Boolean,
): Request {
    val mediaJson = "application/json; charset=utf-8".toMediaType()
    val payload = buildJsonObject {
        sourceAsAnthropic.forEach { (k, v) ->
            if (k == "model") put("model", target.modelId)
            else if (k == "stream") put("stream", stream)
            else put(k, v)
        }
        if ("model" !in sourceAsAnthropic) put("model", target.modelId)
        if ("max_tokens" !in sourceAsAnthropic) put("max_tokens", 8192)
        put("stream", stream)
    }
    return Request.Builder()
        .url("$baseUrl/messages")
        .header("x-api-key", apiKey)
        .header("anthropic-version", "2023-06-01")
        .header("content-type", "application/json")
        .post(applyAnthropicAgentThinking(payload, target).toString().toRequestBody(mediaJson))
        .build()
}
