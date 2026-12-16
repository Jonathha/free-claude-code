package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.fcc.model.ProviderDescriptor
import com.example.ui.theme.LocalFccColors

@Composable
internal fun RowScope.ProviderSaveButton(
    keys: List<String>,
    provider: ProviderDescriptor,
    baseUrl: String,
    proxyUrl: String,
    extraVal: String,
    onSave: (keys: List<String>, baseUrl: String?, proxyUrl: String?, extraKey: String?, extraVal: String?) -> Unit,
) {
    val colors = LocalFccColors.current
    Button(
        onClick = {
            val cleaned = keys.map { it.trim() }.filter { it.isNotEmpty() }
            onSave(cleaned, baseUrl, proxyUrl, provider.requiresExtraField, extraVal)
        },
        colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("save_provider_button"),
    ) {
        Text("Salvar")
    }
}
