package com.example.fcc.proxy

import com.example.fcc.model.ProviderCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun ProviderHttpClient.testProviderImpl(
    providerId: String,
): ProviderCheckResult = withContext(Dispatchers.IO) {
    val cfg = configStore.current()
    val desc = ProviderCatalog.byId(providerId)
    val keys = cfg.apiKeysFor(providerId)
    val baseUrl = cfg.baseUrlFor(providerId).trimEnd('/')
    if (desc != null && desc.staticCredential == null && !desc.isLocal && keys.isEmpty()) {
        return@withContext ProviderCheckResult(providerId, false, "Nenhuma chave de API configurada.")
    }
    if (baseUrl.isBlank()) {
        return@withContext ProviderCheckResult(providerId, false, "URL base está vazia.")
    }

    val modelsResult = fetchModels(providerId)
    if (modelsResult.isSuccess) {
        val models = modelsResult.getOrDefault(emptyList())
        if (models.isNotEmpty()) {
            configStore.update { cur ->
                cur.copy(discoveredModels = cur.discoveredModels + (providerId to models))
            }
        }
        return@withContext ProviderCheckResult(
            providerId = providerId,
            ok = true,
            message = "Conectado (${models.size} modelos encontrados).",
            models = models,
        )
    }
    val err = modelsResult.exceptionOrNull()?.message ?: "Falha na conexão"
    ProviderCheckResult(providerId, false, err)
}
