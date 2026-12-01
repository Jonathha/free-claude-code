package com.example.fcc.agent

import com.example.fcc.model.FccConfig
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal fun buildStreamRequest(url: String, cfg: FccConfig, payload: JsonObject): Request {
    val reqBuilder = Request.Builder()
        .url(url)
        .header("content-type", "application/json")
        .header("anthropic-version", "2023-06-01")
        .post(payload.toString().toRequestBody("application/json".toMediaType()))

    if (cfg.proxyAuthEnabled && cfg.proxyAuthToken.isNotBlank()) {
        reqBuilder.header("x-api-key", cfg.proxyAuthToken)
        reqBuilder.header("Authorization", "Bearer ${cfg.proxyAuthToken}")
    }

    return reqBuilder.build()
}
