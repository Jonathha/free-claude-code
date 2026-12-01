package com.example.fcc.proxy

import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelTarget
import com.example.fcc.model.ProviderApiFormat
import com.example.fcc.model.ProviderCatalog

internal fun resolveOrderedKeys(cfg: FccConfig, target: ModelTarget): List<String> {
    val desc = ProviderCatalog.byId(target.providerId)
    if (desc?.staticCredential != null) return listOf(desc.staticCredential)
    val keys = cfg.apiKeysFor(target.providerId)
    if (keys.isEmpty()) return emptyList()
    val preferredIdx = (target.apiKeyNumber - 1).coerceIn(0, keys.lastIndex)
    if (preferredIdx == 0) return keys
    return buildList {
        add(keys[preferredIdx])
        keys.forEachIndexed { idx, k -> if (idx != preferredIdx) add(k) }
    }
}

internal fun resolveApiFormat(cfg: FccConfig, providerId: String): ProviderApiFormat {
    cfg.customProviders.firstOrNull { it.providerId == providerId }?.let { custom ->
        return when (custom.apiFormat.lowercase()) {
            "anthropic", "anthropic_messages" -> ProviderApiFormat.ANTHROPIC_MESSAGES
            "gemini" -> ProviderApiFormat.GEMINI_NATIVE
            else -> ProviderApiFormat.OPENAI_CHAT
        }
    }
    return ProviderCatalog.byId(providerId)?.apiFormat ?: ProviderApiFormat.OPENAI_CHAT
}

internal fun resolveBaseUrl(cfg: FccConfig, providerId: String): String {
    val raw = cfg.baseUrlFor(providerId).trimEnd('/')
    return if (providerId == "ollama" && !raw.endsWith("/v1")) "$raw/v1" else raw
}
