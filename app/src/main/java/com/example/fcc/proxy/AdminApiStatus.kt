package com.example.fcc.proxy

import com.example.fcc.config.SecureConfigStore
import com.example.fcc.model.MessagingPlatform
import com.example.fcc.model.ProviderCatalog
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun buildAdminStatusJson(
    configStore: SecureConfigStore,
    isServerRunning: () -> Boolean,
    instanceId: String,
    catalogRevision: () -> Long,
): JsonObject {
    val cfg = configStore.current()
    val route = cfg.resolveRoute(cfg.model)
    val cached = buildJsonObject {
        cfg.discoveredModels.forEach { (pid, models) ->
            put(pid, JsonArray(models.sorted().map { JsonPrimitive(it) }))
        }
    }
    return buildJsonObject {
        put("status", if (isServerRunning()) "running" else "stopped")
        put("instance_id", instanceId)
        put("startup", buildJsonObject {
            put("generation_id", 1)
            put("catalog_revision", catalogRevision())
            put("catalog", "ready")
            put("catalog_file", "ready")
            put("providers", buildJsonObject {
                ProviderCatalog.ALL.forEach { p ->
                    put(p.providerId, if (p.isConfigured(cfg)) "ready" else "idle")
                }
            })
            put("code", buildJsonObject { put("state", "disabled") })
            put("messaging", buildJsonObject {
                put("state", if (cfg.messagingPlatform == MessagingPlatform.NONE) "disabled" else "ready")
            })
            put("integrations", buildJsonObject {})
        })
        put("host", cfg.host)
        put("port", cfg.port)
        put("model", cfg.model)
        put("provider", route.primary.providerId)
        put("pending_fields", JsonArray(emptyList()))
        put("provider_status", adminProviderStatusArray(cfg))
        put("cached_models", cached)
        put("proxy_auth_enabled", cfg.proxyAuthEnabled)
    }
}
