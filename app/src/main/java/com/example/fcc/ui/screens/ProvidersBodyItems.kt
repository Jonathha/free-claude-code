package com.example.fcc.ui.screens

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ProviderDescriptor
import com.example.fcc.proxy.ProviderCheckResult

internal fun LazyListScope.ProvidersBodyItems(
    config: FccConfig,
    checkResults: Map<String, ProviderCheckResult>,
    filteredProviders: List<ProviderDescriptor>,
    showRuntimeAdvanced: Boolean,
    onToggleRuntimeAdvanced: () -> Unit,
    onSelectProvider: (ProviderDescriptor) -> Unit,
    onSaveRuntime: (port: Int, authEnabled: Boolean, authToken: String, rateLimit: Int, rateWindow: Int, maxConc: Int, maxAttempts: Int, readTimeout: Double) -> Unit,
) {
    items(filteredProviders, key = { it.providerId }) { provider ->
        ProviderCard(
            provider = provider,
            config = config,
            lastCheck = checkResults[provider.providerId],
            onSelect = onSelectProvider,
        )
    }
    item {
        RuntimeAdvancedToggle(showRuntimeAdvanced = showRuntimeAdvanced, onToggle = onToggleRuntimeAdvanced)
    }
    if (showRuntimeAdvanced) {
        item { RuntimeSettingsCard(config = config, onSaveRuntime = onSaveRuntime) }
    }
}
