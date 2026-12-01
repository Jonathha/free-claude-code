package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ProviderDescriptor
import com.example.fcc.proxy.ProviderCheckResult

@Composable
internal fun ProviderEditorSheet(
    provider: ProviderDescriptor,
    config: FccConfig,
    checkResult: ProviderCheckResult?,
    isTesting: Boolean,
    onTest: () -> Unit,
    onSave: (keys: List<String>, baseUrl: String?, proxyUrl: String?, extraKey: String?, extraVal: String?) -> Unit,
    onClose: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val keys = remember(provider.providerId) {
        mutableStateListOf<String>().apply {
            addAll(config.apiKeysFor(provider.providerId))
            if (isEmpty() && provider.staticCredential == null) add("")
        }
    }
    var revealKeys by remember { mutableStateOf(false) }
    var baseUrl by remember(provider.providerId) { mutableStateOf(config.baseUrlFor(provider.providerId)) }
    var proxyUrl by remember(provider.providerId) { mutableStateOf(config.providerProxies[provider.providerId].orEmpty()) }
    var extraVal by remember(provider.providerId) { mutableStateOf(provider.requiresExtraField?.let { config.providerExtraSettings[it] }.orEmpty()) }
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ProviderEditorHeader(provider) { url -> runCatching { uriHandler.openUri(url) } }
        if (!provider.androidNote.isNullOrBlank()) ProviderAndroidNote(provider.androidNote)
        if (provider.staticCredential == null) {
            ProviderKeysEditor(keys, revealKeys) { revealKeys = !revealKeys }
        }
        ProviderEditorFields(
            provider = provider,
            baseUrl = baseUrl, onBaseUrlChange = { baseUrl = it },
            extraVal = extraVal, onExtraValChange = { extraVal = it },
            proxyUrl = proxyUrl, onProxyUrlChange = { proxyUrl = it },
            checkResult = checkResult,
        )
        ProviderEditorActions(keys, provider, baseUrl, proxyUrl, extraVal, isTesting, onSave, onTest)
    }
}
