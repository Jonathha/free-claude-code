package com.example.fcc.proxy

import com.example.fcc.model.ResolvedRoute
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

    for ((targetIdx, target) in targets.withIndex()) {
        val keys = resolveOrderedKeys(cfg, target)
        if (keys.isEmpty()) {
            failure.status = 401
            failure.message =
                "Missing credential for ${target.providerId}. Configure an API key in Providers."
            logBuffer.warn("Proxy", failure.message)
            continue
        }

        runKeyAttempts(cfg, clientFormat, requestJson, route, target, keys, stream, failure)
            ?.let { return it }

        if (targetIdx < targets.lastIndex) {
            logBuffer.info(
                "Proxy",
                "Falling back from ${target.fullRef} -> ${targets[targetIdx + 1].fullRef}"
            )
        }
    }

    failedRequests.incrementAndGet()
    lastError = failure.message
    return ProxyDispatchResult.Failure(failure.status, failure.message)
}
