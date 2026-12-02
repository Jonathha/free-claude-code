package com.example.fcc.proxy

import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelTarget
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal fun buildCloudflareRequest(
    cfg: FccConfig,
    baseUrl: String,
    clientFormat: ClientWireFormat,
    requestJson: JsonObject,
    sourceAsAnthropic: JsonObject,
    target: ModelTarget,
    apiKey: String,
    stream: Boolean,
): Request? {
    val mediaJson = "application/json; charset=utf-8".toMediaType()
    val accountId = cfg.providerExtraSettings["cloudflare_account_id"]?.trim().orEmpty()
    if (accountId.isBlank()) return null
    val chatPayload = if (clientFormat == ClientWireFormat.OPENAI_CHAT) {
        buildJsonObject {
            requestJson.forEach { (k, v) -> if (k != "model" && k != "stream") put(k, v) }
            put("model", target.modelId)
            put("stream", stream)
        }
    } else {
        WireTranslators.anthropicToOpenAiChat(sourceAsAnthropic, target).let { base ->
            buildJsonObject {
                base.forEach { (k, v) -> put(k, v) }
                put("stream", stream)
            }
        }
    }
    val url = "$baseUrl/accounts/$accountId/ai/v1/chat/completions"
    return Request.Builder()
        .url(url)
        .header("Authorization", "Bearer $apiKey")
        .header("content-type", "application/json")
        .post(chatPayload.toString().toRequestBody(mediaJson))
        .build()
}
