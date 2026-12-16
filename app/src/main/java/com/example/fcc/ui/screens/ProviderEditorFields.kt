package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.fcc.model.ProviderDescriptor
import com.example.fcc.proxy.ProviderCheckResult

@Composable
internal fun ProviderEditorFields(
    provider: ProviderDescriptor,
    baseUrl: String,
    onBaseUrlChange: (String) -> Unit,
    extraVal: String,
    onExtraValChange: (String) -> Unit,
    proxyUrl: String,
    onProxyUrlChange: (String) -> Unit,
    checkResult: ProviderCheckResult?,
) {
    if (provider.baseUrlEditable || provider.isLocal) {
        OutlinedTextField(
            value = baseUrl,
            onValueChange = onBaseUrlChange,
            label = { Text("URL Base") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (provider.requiresExtraField != null) {
        OutlinedTextField(
            value = extraVal,
            onValueChange = onExtraValChange,
            label = { Text(provider.extraFieldLabel ?: provider.requiresExtraField) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    OutlinedTextField(
        value = proxyUrl,
        onValueChange = onProxyUrlChange,
        label = { Text("Proxy HTTP/SOCKS opcional") },
        placeholder = { Text("http://127.0.0.1:7890") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    if (checkResult != null) {
        ProviderCheckMessage(checkResult)
    }
}
