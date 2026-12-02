package com.example.fcc.proxy

import com.example.fcc.model.ProviderApiFormat
import com.example.fcc.model.ProviderCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun ProviderHttpClient.fetchModelsImpl(
    providerId: String,
): Result<List<String>> = withContext(Dispatchers.IO) {
    runCatching {
        val cfg = configStore.current()
        val desc = ProviderCatalog.byId(providerId)
        val baseUrl = cfg.baseUrlFor(providerId).trimEnd('/')
        if (baseUrl.isBlank()) error("Base URL is empty")
        val apiKey = desc?.staticCredential ?: cfg.apiKeysFor(providerId).firstOrNull().orEmpty()
        if (apiKey.isBlank() && desc?.isLocal != true) error("Missing API key")

        if (desc?.apiFormat == ProviderApiFormat.DEEPSEEK_WEB) {
            return@runCatching listOf("deepseek-chat", "deepseek-reasoner")
        }

        if (desc?.apiFormat == ProviderApiFormat.OPENAI_CODEX) {
            onBeforeOpenAiCodexAttempt?.invoke()
        }
        val latestCfg =
            if (desc?.apiFormat == ProviderApiFormat.OPENAI_CODEX) configStore.current() else cfg
        val activeApiKey = if (desc?.apiFormat == ProviderApiFormat.OPENAI_CODEX) {
            latestCfg.openaiAccessToken.ifBlank { apiKey }
        } else {
            apiKey
        }

        val client = buildClient(latestCfg, providerId)
        val reqBuilder = buildModelsRequest(desc, providerId, baseUrl, activeApiKey, latestCfg)
        client.newCall(reqBuilder.get().build()).execute().use { resp ->
            parseModelsResponse(resp, desc, providerId)
        }
    }
}
