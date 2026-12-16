package com.example.fcc.proxy

import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelTarget
import com.example.fcc.model.ResolvedRoute
import kotlinx.serialization.json.JsonObject

internal suspend fun ProviderHttpClient.runKeyAttempts(
    cfg: FccConfig,
    clientFormat: ClientWireFormat,
    requestJson: JsonObject,
    route: ResolvedRoute,
    target: ModelTarget,
    keys: List<String>,
    stream: Boolean,
    failure: DispatchFailure,
): ProxyDispatchResult? {
    for ((keyIdx, apiKey) in keys.withIndex()) {
        val configuredAttempts = cfg.providerMaxAttempts.coerceIn(1, 8)
        val maxAttempts = if (target.providerId == "deepseek_web") 1 else configuredAttempts
        for (attempt in 1..maxAttempts) {
            val outcome = trySingleAttempt(
                cfg = cfg,
                clientFormat = clientFormat,
                requestJson = requestJson,
                requestedModel = route.requestedModel,
                target = target,
                apiKey = apiKey,
                stream = stream,
            )
            if (outcome is AttemptResult.Success) {
                lastError = null
                return outcome.result
            }
            val retry = handleFailedOutcome(outcome, target, keyIdx, attempt, maxAttempts, failure)
            if (target.providerId == "deepseek_web") return null
            if (!retry) {
                break
            }
        }
    }
    return null
}
