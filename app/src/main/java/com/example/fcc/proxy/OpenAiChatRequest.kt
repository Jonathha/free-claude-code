package com.example.fcc.proxy

import com.example.fcc.model.ModelTarget
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal fun buildOpenAiChatRequest(
    baseUrl: String,
    clientFormat: ClientWireFormat,
    requestJson: JsonObject,
    sourceAsAnthropic: JsonObject,
    target: ModelTarget,
    apiKey: String,
    stream: Boolean,
): Request {
    val mediaJson = "application/json; charset=utf-8".toMediaType()
    val chatPayload = when (clientFormat) {
        ClientWireFormat.OPENAI_CHAT -> buildJsonObject {
            requestJson.forEach { (k, v) -> if (k != "model" && k != "stream") put(k, v) }
            put("model", target.modelId)
            put("stream", stream)
        }
        ClientWireFormat.OPENAI_RESPONSES ->
            WireTranslators.openAiResponsesToOpenAiChat(requestJson, target).let { base ->
                buildJsonObject {
                    base.forEach { (k, v) -> put(k, v) }
                    put("stream", stream)
                }
            }
        else -> WireTranslators.anthropicToOpenAiChat(sourceAsAnthropic, target).let { base ->
            buildJsonObject {
                base.forEach { (k, v) -> put(k, v) }
                put("stream", stream)
            }
        }
    }
    return Request.Builder()
        .url("$baseUrl/chat/completions")
        .header("Authorization", "Bearer $apiKey")
        .header("content-type", "application/json")
        .post(chatPayload.toString().toRequestBody(mediaJson))
        .build()
}
