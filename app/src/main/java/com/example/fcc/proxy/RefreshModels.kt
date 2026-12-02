package com.example.fcc.proxy

import com.example.fcc.model.ProviderCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun ProviderHttpClient.refreshAllConfiguredModelsImpl():
    Map<String, List<String>> = withContext(Dispatchers.IO) {
    val cfg = configStore.current()
    val updated = linkedMapOf<String, List<String>>()
    val candidateIds = ProviderCatalog.ALL.filter { it.isConfigured(cfg) }.map { it.providerId } +
        cfg.customProviders.map { it.providerId }
    for (pid in candidateIds.distinct()) {
        fetchModels(pid).onSuccess { models ->
            if (models.isNotEmpty()) updated[pid] = models
        }
    }
    if (updated.isNotEmpty()) {
        configStore.update { cur ->
            cur.copy(discoveredModels = cur.discoveredModels + updated)
        }
    }
    updated
}
