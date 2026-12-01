package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.fcc.model.ProviderDescriptor

@Composable
internal fun RowScope.ProviderTestButton(
    keys: List<String>,
    provider: ProviderDescriptor,
    baseUrl: String,
    proxyUrl: String,
    extraVal: String,
    isTesting: Boolean,
    onSave: (keys: List<String>, baseUrl: String?, proxyUrl: String?, extraKey: String?, extraVal: String?) -> Unit,
    onTest: () -> Unit,
) {
    OutlinedButton(
        onClick = {
            val cleaned = keys.map { it.trim() }.filter { it.isNotEmpty() }
            onSave(cleaned, baseUrl, proxyUrl, provider.requiresExtraField, extraVal)
            onTest()
        },
        enabled = !isTesting,
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("test_provider_button"),
    ) {
        if (isTesting) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text("Salvar e Testar")
    }
}
