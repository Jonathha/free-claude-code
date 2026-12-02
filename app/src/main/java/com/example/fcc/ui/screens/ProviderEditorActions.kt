package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.model.ProviderDescriptor

@Composable
internal fun ProviderEditorActions(
    keys: List<String>,
    provider: ProviderDescriptor,
    baseUrl: String,
    proxyUrl: String,
    extraVal: String,
    isTesting: Boolean,
    onSave: (keys: List<String>, baseUrl: String?, proxyUrl: String?, extraKey: String?, extraVal: String?) -> Unit,
    onTest: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ProviderTestButton(keys, provider, baseUrl, proxyUrl, extraVal, isTesting, onSave, onTest)
        ProviderSaveButton(keys, provider, baseUrl, proxyUrl, extraVal, onSave)
    }
}
