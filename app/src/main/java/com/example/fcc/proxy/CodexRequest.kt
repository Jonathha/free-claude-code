package com.example.fcc.proxy

import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelTarget
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal fun buildCodexRequest(
    cfg: FccConfig,
    baseUrl: String,
    sourceAsAnthropic: JsonObject,
    target: ModelTarget,
    apiKey: String,
): Request {
    val mediaJson = "application/json; charset=utf-8".toMediaType()
    val codexPayload = WireTranslators.anthropicToCodexResponses(sourceAsAnthropic, target)
    val reqBuilder = Request.Builder()
        .url("$baseUrl/responses")
        .header("Authorization", "Bearer $apiKey")
        .header("originator", "codex_cli_rs")
        .header("Accept", "text/event-stream")
        .header("content-type", "application/json")
        .post(codexPayload.toString().toRequestBody(mediaJson))
    if (cfg.openaiAccountId.isNotBlank()) {
        reqBuilder.header("ChatGPT-Account-ID", cfg.openaiAccountId)
    }
    return reqBuilder.build()
}
