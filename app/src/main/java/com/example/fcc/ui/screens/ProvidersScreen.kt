package com.example.fcc.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.fcc.model.CustomProviderDef
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ProviderDescriptor
import com.example.fcc.proxy.ProviderCheckResult

@Composable
fun ProvidersScreen(
    config: FccConfig,
    checkResults: Map<String, ProviderCheckResult>,
    testingProviderId: String?,
    refreshingAll: Boolean,
    onRefreshAllModels: () -> Unit,
    onTestProvider: (String) -> Unit,
    onSaveProvider: (providerId: String, keys: List<String>, baseUrl: String?, proxyUrl: String?, extraKey: String?, extraVal: String?) -> Unit,
    onSaveCustomProvider: (CustomProviderDef) -> Unit,
    onDeleteCustomProvider: (String) -> Unit,
    onSaveRuntime: (port: Int, authEnabled: Boolean, authToken: String, rateLimit: Int, rateWindow: Int, maxConc: Int, maxAttempts: Int, readTimeout: Double) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(ProviderFilter.ALL) }
    var selectedProvider by remember { mutableStateOf<ProviderDescriptor?>(null) }
    var showAddCustom by remember { mutableStateOf(false) }
    var showRuntimeAdvanced by remember { mutableStateOf(false) }
    val filteredProviders = remember(config, search, filter) { filterProviders(config, search, filter) }

    ProvidersLazyColumn(
        config = config,
        checkResults = checkResults,
        refreshingAll = refreshingAll,
        search = search,
        onSearchChange = { search = it },
        filter = filter,
        onFilterChange = { filter = it },
        filteredProviders = filteredProviders,
        showRuntimeAdvanced = showRuntimeAdvanced,
        onToggleRuntimeAdvanced = { showRuntimeAdvanced = !showRuntimeAdvanced },
        onRefreshAllModels = onRefreshAllModels,
        onAddCustom = { showAddCustom = true },
        onSelectProvider = { selectedProvider = it },
        onDeleteCustomProvider = onDeleteCustomProvider,
        onSaveRuntime = onSaveRuntime,
    )

    ProvidersOverlays(
        selectedProvider = selectedProvider,
        config = config,
        checkResults = checkResults,
        testingProviderId = testingProviderId,
        showAddCustom = showAddCustom,
        onTestProvider = onTestProvider,
        onSaveProvider = onSaveProvider,
        onSaveCustomProvider = onSaveCustomProvider,
        onDismissProvider = { selectedProvider = null },
        onDismissCustom = { showAddCustom = false },
    )
}
