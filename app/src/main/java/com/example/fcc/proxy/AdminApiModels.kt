package com.example.fcc.proxy

import com.example.fcc.config.SecureConfigStore
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun buildAdminModelsJson(configStore: SecureConfigStore): JsonObject {
    val cfg = configStore.current()
    val refs = cfg.allModelRefs()
    return buildJsonObject {
        put("models", buildJsonArray {
            refs.forEach { ref ->
                add(buildJsonObject {
                    put("value", ref)
                    put("label", ref)
                })
            }
        })
    }
}

internal suspend fun refreshAdminModelsJson(
    providerClient: ProviderHttpClient,
    getModelsJson: () -> JsonObject,
    advanceRevision: () -> Unit,
): JsonObject {
    val updated = providerClient.refreshAllConfiguredModels()
    advanceRevision()
    return buildJsonObject {
        put("ok", true)
        put("refreshed_providers", updated.size)
        put("models", getModelsJson()["models"] ?: JsonArray(emptyList()))
    }
}

internal suspend fun testAdminProviderJson(
    providerClient: ProviderHttpClient,
    providerId: String,
    advanceRevision: () -> Unit,
): JsonObject {
    val res = providerClient.testProvider(providerId)
    advanceRevision()
    return buildJsonObject {
        put("provider_id", res.providerId)
        put("ok", res.ok)
        put("message", res.message)
        put("model_count", res.models.size)
    }
}
