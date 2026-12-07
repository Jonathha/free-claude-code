package com.example.fcc.proxy

import com.example.fcc.model.CustomProviderDef
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ProviderCatalog
import com.example.fcc.model.ProviderDescriptor
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal fun applyAdminCustomProviderMutation(cfg: FccConfig, mut: JsonObject): FccConfig {
    val action = mut["action"]?.jsonPrimitiveOrNull()?.contentOrNull ?: return cfg
    val pid = mut["provider_id"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
    if (pid.isBlank()) return cfg
    if (action == "delete") {
        return cfg.copy(customProviders = cfg.customProviders.filterNot { it.providerId == pid })
    }
    val def = CustomProviderDef(
        providerId = pid,
        displayName = mut["display_name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: pid,
        baseUrl = mut["base_url"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty(),
        apiFormat = mut["api_format"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "openai_chat",
        modelIds = (mut["model_ids"] as? JsonArray)?.mapNotNull { it.jsonPrimitiveOrNull()?.contentOrNull }.orEmpty(),
        apiKeys = (mut["api_keys"] as? JsonArray)?.mapNotNull { it.jsonPrimitiveOrNull()?.contentOrNull }.orEmpty(),
    )
    return cfg.copy(customProviders = cfg.customProviders.filterNot { it.providerId == pid } + def)
}

internal fun adminMaskedKeyProjection(id: String, keys: List<String>): JsonObject = buildJsonObject {
    put("id", id)
    put("count", keys.size)
    put("items", buildJsonArray {
        keys.forEachIndexed { idx, _ ->
            add(buildJsonObject {
                put("index", idx + 1)
                put("masked", "********")
            })
        }
    })
}

internal fun adminProviderStatusArray(cfg: FccConfig): JsonArray = buildJsonArray {
    ProviderCatalog.ALL.forEach { p ->
        add(providerStatusObject(p, cfg))
    }
}

private fun providerStatusObject(p: ProviderDescriptor, cfg: FccConfig): JsonObject {
    val configured = p.isConfigured(cfg)
    val envList = listOfNotNull(p.credentialEnv)
    return buildJsonObject {
        put("provider_id", p.providerId)
        put("display_name", p.displayName)
        put("website_url", p.websiteUrl)
        put("logo", "providers/${p.logoFilename}")
        put("auth_kind", p.authKind.wireValue)
        put("status", if (configured) "configured" else "needs_setup")
        put("kind", if (p.isLocal) "local" else "hosted")
        put("settings_keys", JsonArray(envList.map { JsonPrimitive(it) }))
        put("missing_configuration_keys", if (configured) JsonArray(emptyList()) else JsonArray(envList.map { JsonPrimitive(it) }))
        if (p.credentialUrl != null) put("credential_url", p.credentialUrl)
    }
}
