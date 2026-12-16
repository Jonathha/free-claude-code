package com.example.fcc.ui.screens

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import com.example.fcc.model.FccConfig
import com.example.fcc.ui.components.QuotaDisclaimerBanner

internal fun LazyListScope.ProvidersHeaderItems(
    config: FccConfig,
    refreshingAll: Boolean,
    search: String,
    onSearchChange: (String) -> Unit,
    filter: ProviderFilter,
    onFilterChange: (ProviderFilter) -> Unit,
    onRefreshAllModels: () -> Unit,
    onAddCustom: () -> Unit,
    onDeleteCustomProvider: (String) -> Unit,
) {
    item { QuotaDisclaimerBanner() }
    item {
        ProvidersActionRow(
            refreshingAll = refreshingAll,
            onRefreshAllModels = onRefreshAllModels,
            onAddCustom = onAddCustom,
        )
    }
    item {
        ProvidersSearchBox(
            search = search,
            onSearchChange = onSearchChange,
            filter = filter,
            onFilterChange = onFilterChange,
        )
    }
    if (config.customProviders.isNotEmpty()) {
        item { CustomProvidersHeader(count = config.customProviders.size) }
        items(config.customProviders, key = { "custom_${it.providerId}" }) { cp ->
            CustomProviderRow(cp = cp, onDelete = onDeleteCustomProvider)
        }
    }
}
