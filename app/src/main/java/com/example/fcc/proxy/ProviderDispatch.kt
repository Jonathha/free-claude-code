package com.example.fcc.proxy

import com.example.fcc.model.ResolvedRoute
import com.example.fcc.auth.DeepSeekWebLocalRuns
import kotlinx.serialization.json.JsonObject

internal suspend fun ProviderHttpClient.dispatchImpl(
    clientFormat: ClientWireFormat,
    requestJson: JsonObject,
    route: ResolvedRoute,
    stream: Boolean,
): ProxyDispatchResult {
    totalRequests.incrementAndGet()
    val cfg = configStore.current()
    val targets = listOf(route.primary) + route.fallbacks
    val failure = DispatchFailure(502, "No configured API key for ${route.primary.providerId}.")

    var lastTargetRef: String? = null
    val nativeEdit = DeepSeekWebLocalRuns.find(requestJson)?.isEdit == true
    for ((targetIdx, target) in targets.withIndex()) {
        val keys = resolveOrderedKeys(cfg, target)
        if (keys.isEmpty()) {
            lastTargetRef = null
            failure.status = 401
            failure.message =
                "Missing credential for ${target.providerId}. Configure an API key in Providers."
            logBuffer.warn("Proxy", failure.message)
            if (nativeEdit && target.providerId == "deepseek_web") break
            continue
        }

        lastTargetRef = target.fullRef
        runKeyAttempts(cfg, clientFormat, requestJson, route, target, keys, stream, failure)
            ?.let { return it }

        if (target.providerId == "deepseek_web" &&
            (nativeEdit || com.example.fcc.auth.isDeepSeekVerificationRequired(failure.message) ||
                com.example.fcc.auth.isDeepSeekFileTransportError(failure.message))) break
        if (targetIdx < targets.lastIndex) {
            logBuffer.info(
                "Proxy",
                "Falling back from ${target.fullRef} -> ${targets[targetIdx + 1].fullRef}"
            )
        }
    }

    failedRequests.incrementAndGet()
    lastError = failure.message
    return ProxyDispatchResult.Failure(failure.status, failure.message, lastTargetRef, failure.contextLimitTargetRef)
}
