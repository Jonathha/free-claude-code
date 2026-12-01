package com.example.fcc.proxy

import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelTarget
import com.example.fcc.model.ProviderApiFormat
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal fun buildGeminiRequest(
    cfg: FccConfig,
    format: ProviderApiFormat,
    baseUrl: String,
    sourceAsAnthropic: JsonObject,
    target: ModelTarget,
    apiKey: String,
    stream: Boolean,
): Request? {
    val mediaJson = "application/json; charset=utf-8".toMediaType()
    val gemPayload = WireTranslators.anthropicToGemini(sourceAsAnthropic, target)
    val action = if (stream) "streamGenerateContent?alt=sse" else "generateContent"
    val url = if (format == ProviderApiFormat.VERTEX_AI) {
        val project = cfg.providerExtraSettings["vertex_project_id"]?.trim().orEmpty()
        val loc = cfg.providerExtraSettings["vertex_location"]?.trim()?.ifBlank { "global" } ?: "global"
        if (project.isBlank()) return null
        "$baseUrl/v1/projects/$project/locations/$loc/publishers/google/models/${target.modelId}:$action"
    } else {
        "$baseUrl/models/${target.modelId}:$action"
    }
    val builder = Request.Builder()
        .url(url)
        .header("content-type", "application/json")
        .post(gemPayload.toString().toRequestBody(mediaJson))
    if (format == ProviderApiFormat.VERTEX_AI) {
        builder.header("Authorization", "Bearer $apiKey")
    } else {
        builder.header("x-goog-api-key", apiKey)
    }
    return builder.build()
}
