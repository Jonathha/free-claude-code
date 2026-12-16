package com.example.fcc.ui.screens

import androidx.compose.runtime.Composable
import com.example.fcc.model.CustomProviderDef
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ProviderDescriptor
import com.example.fcc.proxy.ProviderCheckResult

@Composable
internal fun ProvidersOverlays(
    selectedProvider: ProviderDescriptor?,
    config: FccConfig,
    checkResults: Map<String, ProviderCheckResult>,
    testingProviderId: String?,
    showAddCustom: Boolean,
    onTestProvider: (String) -> Unit,
    onSaveProvider: (providerId: String, keys: List<String>, baseUrl: String?, proxyUrl: String?, extraKey: String?, extraVal: String?) -> Unit,
    onSaveCustomProvider: (CustomProviderDef) -> Unit,
    onDismissProvider: () -> Unit,
    onDismissCustom: () -> Unit,
) {
    selectedProvider?.let { provider ->
        ProviderEditorHost(
            provider = provider,
            config = config,
            checkResult = checkResults[provider.providerId],
            isTesting = testingProviderId == provider.providerId,
            onTest = { onTestProvider(provider.providerId) },
            onSave = { keys, baseUrl, proxyUrl, extraKey, extraVal ->
                onSaveProvider(provider.providerId, keys, baseUrl, proxyUrl, extraKey, extraVal)
            },
            onDismiss = onDismissProvider,
        )
    }
    if (showAddCustom) {
        CustomProviderHost(onSave = onSaveCustomProvider, onDismiss = onDismissCustom)
    }
}
