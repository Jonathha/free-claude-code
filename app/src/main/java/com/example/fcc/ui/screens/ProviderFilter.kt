package com.example.fcc.ui.screens

import com.example.fcc.model.FccConfig
import com.example.fcc.model.ProviderCatalog
import com.example.fcc.model.ProviderDescriptor

internal enum class ProviderFilter(val label: String) {
    ALL("Todos (61+)"),
    CONFIGURED("Configurados"),
    NEEDS_SETUP("Pendentes"),
    LOCAL("Local"),
}

internal fun filterProviders(
    config: FccConfig,
    search: String,
    filter: ProviderFilter,
): List<ProviderDescriptor> {
    val q = search.trim().lowercase()
    return ProviderCatalog.ALL.filter { p ->
        val matchesQuery = q.isEmpty() ||
            p.displayName.lowercase().contains(q) ||
            p.providerId.lowercase().contains(q)
        val matchesFilter = when (filter) {
            ProviderFilter.ALL -> true
            ProviderFilter.CONFIGURED -> p.isConfigured(config)
            ProviderFilter.NEEDS_SETUP -> !p.isConfigured(config)
            ProviderFilter.LOCAL -> p.isLocal
        }
        matchesQuery && matchesFilter
    }
}
