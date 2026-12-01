package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ProviderKeysEditor(
    keys: SnapshotStateList<String>,
    revealKeys: Boolean,
    onToggleReveal: () -> Unit,
) {
    val colors = LocalFccColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Chaves de API em ordem (#1, #2...)", style = MaterialTheme.typography.labelLarge, color = colors.textStrong)
        Row {
            IconButton(onClick = onToggleReveal) {
                Icon(
                    if (revealKeys) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = "Mostrar ou ocultar chaves",
                )
            }
            IconButton(onClick = { keys.add("") }) {
                Icon(Icons.Default.Add, contentDescription = "Adicionar chave")
            }
        }
    }
    keys.forEachIndexed { idx, value ->
        ProviderKeyRow(keys = keys, idx = idx, value = value, revealKeys = revealKeys)
    }
}
