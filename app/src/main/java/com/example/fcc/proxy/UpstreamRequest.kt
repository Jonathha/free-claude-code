package com.example.fcc.proxy

import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelTarget
import com.example.fcc.model.ProviderApiFormat
import kotlinx.serialization.json.JsonObject
import okhttp3.Request

internal fun buildUpstreamRequest(
    cfg: FccConfig,
    format: ProviderApiFormat,
    baseUrl: String,
    clientFormat: ClientWireFormat,
    requestJson: JsonObject,
    target: ModelTarget,
    apiKey: String,
    stream: Boolean,
): Request? {
    val sourceAsAnthropic = resolveSourceAsAnthropic(clientFormat, requestJson, target)
    return when (format) {
        ProviderApiFormat.ANTHROPIC_MESSAGES ->
            buildAnthropicMessagesRequest(baseUrl, sourceAsAnthropic, target, apiKey, stream)
        ProviderApiFormat.GEMINI_NATIVE, ProviderApiFormat.VERTEX_AI ->
            buildGeminiRequest(cfg, format, baseUrl, sourceAsAnthropic, target, apiKey, stream)
        ProviderApiFormat.CLOUDFLARE_WORKERS_AI -> buildCloudflareRequest(
            cfg,
            baseUrl,
            clientFormat,
            requestJson,
            sourceAsAnthropic,
            target,
            apiKey,
            stream,
        )
        ProviderApiFormat.OPENAI_CHAT -> buildOpenAiChatRequest(
            baseUrl,
            clientFormat,
            requestJson,
            sourceAsAnthropic,
            target,
            apiKey,
            stream,
        )
        ProviderApiFormat.OPENAI_CODEX ->
            buildCodexRequest(cfg, baseUrl, sourceAsAnthropic, target, apiKey)
        ProviderApiFormat.DEEPSEEK_WEB -> null
    }
}

internal fun resolveSourceAsAnthropic(
    clientFormat: ClientWireFormat,
    requestJson: JsonObject,
    target: ModelTarget,
): JsonObject = when (clientFormat) {
    ClientWireFormat.ANTHROPIC_MESSAGES -> requestJson
    ClientWireFormat.OPENAI_CHAT -> openAiChatAsAnthropic(requestJson)
    ClientWireFormat.OPENAI_RESPONSES -> {
        val chat = WireTranslators.openAiResponsesToOpenAiChat(requestJson, target)
        openAiChatAsAnthropic(chat)
    }
    ClientWireFormat.GEMINI_NATIVE -> geminiAsAnthropic(requestJson)
}
