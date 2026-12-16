package com.example.fcc.proxy

import com.example.fcc.model.FccConfig
import com.example.fcc.model.ProviderApiFormat
import com.example.fcc.model.ProviderDescriptor
import okhttp3.Request

internal fun buildModelsRequest(
    desc: ProviderDescriptor?,
    providerId: String,
    baseUrl: String,
    activeApiKey: String,
    latestCfg: FccConfig,
): Request.Builder {
    val reqBuilder = Request.Builder()
    when {
        desc?.apiFormat == ProviderApiFormat.OPENAI_CODEX -> {
            reqBuilder.url("$baseUrl/models?client_version=1.0.0")
                .header("Authorization", "Bearer $activeApiKey")
                .header("originator", "codex_cli_rs")
            if (latestCfg.openaiAccountId.isNotBlank()) {
                reqBuilder.header("ChatGPT-Account-ID", latestCfg.openaiAccountId)
            }
        }
        desc?.apiFormat == ProviderApiFormat.GEMINI_NATIVE -> {
            reqBuilder.url("$baseUrl/models?pageSize=200")
                .header("x-goog-api-key", activeApiKey)
        }
        desc?.apiFormat == ProviderApiFormat.ANTHROPIC_MESSAGES -> {
            reqBuilder.url("$baseUrl/models")
                .header("x-api-key", activeApiKey)
                .header("anthropic-version", "2023-06-01")
        }
        providerId == "ollama" -> {
            reqBuilder.url("${baseUrl.removeSuffix("/v1")}/api/tags")
        }
        else -> {
            val modelsUrl = if (baseUrl.endsWith("/models")) baseUrl else "$baseUrl/models"
            reqBuilder.url(modelsUrl)
            if (activeApiKey.isNotBlank()) reqBuilder.header("Authorization", "Bearer $activeApiKey")
        }
    }
    return reqBuilder
}
