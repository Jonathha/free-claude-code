package com.example.fcc.proxy

import com.example.fcc.model.FccConfig
import com.example.fcc.agent.withActualAgentEffort
import com.example.fcc.model.ModelTarget
import com.example.fcc.model.ProviderApiFormat
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.JsonObject

internal suspend fun ProviderHttpClient.trySingleAttempt(
    cfg: FccConfig,
    clientFormat: ClientWireFormat,
    requestJson: JsonObject,
    requestedModel: String,
    target: ModelTarget,
    apiKey: String,
    stream: Boolean,
): AttemptResult = semaphoreFor(cfg).withPermit {
    acquireRateSlot(cfg, target.providerId)
    val format = resolveApiFormat(cfg, target.providerId)
    val effectiveRequest = if (clientFormat == ClientWireFormat.ANTHROPIC_MESSAGES)
        withActualAgentEffort(requestJson, target.reasoning) else requestJson
    if (format == ProviderApiFormat.DEEPSEEK_WEB) {
        val handler = onDeepSeekWebDispatch
            ?: return@withPermit AttemptResult.HttpError(500, "DeepSeek Web bridge indisponível.")
        val sourceAsAnthropic = resolveSourceAsAnthropic(clientFormat, effectiveRequest, target)
        return@withPermit handler(clientFormat, sourceAsAnthropic, target, requestedModel, stream)
    }
    if (format == ProviderApiFormat.OPENAI_CODEX) {
        onBeforeOpenAiCodexAttempt?.invoke()
    }
    val latestCfg = if (format == ProviderApiFormat.OPENAI_CODEX) configStore.current() else cfg
    val effectiveKey = if (format == ProviderApiFormat.OPENAI_CODEX) {
        latestCfg.openaiAccessToken.ifBlank { apiKey }
    } else {
        apiKey
    }
    val baseUrl = resolveBaseUrl(latestCfg, target.providerId)
    if (baseUrl.isBlank()) {
        return@withPermit AttemptResult.HttpError(
            400,
            "Base URL is empty for provider ${target.providerId}",
        )
    }

    val httpRequest = buildUpstreamRequest(
        cfg = latestCfg,
        format = format,
        baseUrl = baseUrl,
        clientFormat = clientFormat,
        requestJson = effectiveRequest,
        target = target,
        apiKey = effectiveKey,
        stream = stream,
    ) ?: return@withPermit AttemptResult.HttpError(
        400,
        "Missing provider configuration for ${target.providerId}",
    )

    executeHttpAttempt(cfg, clientFormat, format, httpRequest, requestedModel, target, stream)
}
