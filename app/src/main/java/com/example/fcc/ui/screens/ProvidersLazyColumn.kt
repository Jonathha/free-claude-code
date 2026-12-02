package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ProviderDescriptor
import com.example.fcc.proxy.ProviderCheckResult

@Composable
internal fun ProvidersLazyColumn(
    config: FccConfig,
    checkResults: Map<String, ProviderCheckResult>,
    refreshingAll: Boolean,
    search: String,
    onSearchChange: (String) -> Unit,
    filter: ProviderFilter,
    onFilterChange: (ProviderFilter) -> Unit,
    filteredProviders: List<ProviderDescriptor>,
    showRuntimeAdvanced: Boolean,
    onToggleRuntimeAdvanced: () -> Unit,
    onRefreshAllModels: () -> Unit,
    onAddCustom: () -> Unit,
    onSelectProvider: (ProviderDescriptor) -> Unit,
    onDeleteCustomProvider: (String) -> Unit,
    onSaveRuntime: (port: Int, authEnabled: Boolean, authToken: String, rateLimit: Int, rateWindow: Int, maxConc: Int, maxAttempts: Int, readTimeout: Double) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("providers_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ProvidersHeaderItems(
            config = config,
            refreshingAll = refreshingAll,
            search = search,
            onSearchChange = onSearchChange,
            filter = filter,
            onFilterChange = onFilterChange,
            onRefreshAllModels = onRefreshAllModels,
            onAddCustom = onAddCustom,
            onDeleteCustomProvider = onDeleteCustomProvider,
        )
        ProvidersBodyItems(
            config = config,
            checkResults = checkResults,
            filteredProviders = filteredProviders,
            showRuntimeAdvanced = showRuntimeAdvanced,
            onToggleRuntimeAdvanced = onToggleRuntimeAdvanced,
            onSelectProvider = onSelectProvider,
            onSaveRuntime = onSaveRuntime,
        )
    }
}
