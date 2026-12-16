package com.example.fcc.proxy

import com.example.fcc.config.AssetExtractor
import com.example.fcc.config.SecureConfigStore
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun buildAdminConfigJson(
    configStore: SecureConfigStore,
    assetExtractor: AssetExtractor,
    catalogRevision: () -> Long,
): JsonObject {
    val cfg = configStore.current()
    val fields = buildAdminConfigFields(cfg)
    return buildJsonObject {
        put("sections", buildAdminConfigSections())
        put("fields", JsonArray(fields))
        put("paths", buildJsonObject {
            put("managed", "${assetExtractor.fccHomeDir.absolutePath}/secure_config")
        })
        put("provider_status", adminProviderStatusArray(cfg))
        put("custom_providers", buildJsonArray {
            cfg.customProviders.forEach { cp ->
                add(buildJsonObject {
                    put("provider_id", cp.providerId)
                    put("display_name", cp.displayName)
                    put("base_url", cp.baseUrl)
                    put("api_format", cp.apiFormat)
                    put("reasoning_format", cp.reasoningFormat)
                    put("reasoning_history_format", cp.reasoningHistoryFormat)
                    put("model_ids", JsonArray(cp.modelIds.map { JsonPrimitive(it) }))
                    put("api_keys", adminMaskedKeyProjection("custom:${cp.providerId}", cp.apiKeys))
                })
            }
        })
        put("revision", "rev_${catalogRevision()}")
    }
}

private fun buildAdminConfigSections(): JsonArray = buildJsonArray {
    fun sec(id: String, label: String, desc: String, advanced: Boolean = false) = buildJsonObject {
        put("id", id); put("label", label); put("description", desc); put("advanced", advanced)
    }
    add(sec("runtime", "Runtime", "Local proxy binding, auth, rate limit, and concurrency"))
    add(sec("models", "Models & Reasoning", "Default, tier overrides, and fallback chain"))
    add(sec("web_tools", "Web Tools", "Web fetch permissions and URL schemes", advanced = true))
    add(sec("messaging", "Messaging", "Telegram and Discord bot configuration"))
    add(sec("voice", "Voice & Whisper", "Voice note transcription settings", advanced = true))
}
