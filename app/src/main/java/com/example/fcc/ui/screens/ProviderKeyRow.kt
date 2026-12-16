package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ProviderKeyRow(
    keys: SnapshotStateList<String>,
    idx: Int,
    value: String,
    revealKeys: Boolean,
) {
    val colors = LocalFccColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = { keys[idx] = it },
            label = { Text("Chave #${idx + 1}") },
            leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
            visualTransformation = if (revealKeys) VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("provider_key_input_$idx"),
        )
        if (idx > 0) {
            IconButton(onClick = { keys.add(idx - 1, keys.removeAt(idx)) }) {
                Icon(Icons.Default.ArrowUpward, contentDescription = "Subir chave")
            }
        }
        if (idx < keys.lastIndex) {
            IconButton(onClick = { keys.add(idx + 1, keys.removeAt(idx)) }) {
                Icon(Icons.Default.ArrowDownward, contentDescription = "Descer chave")
            }
        }
        IconButton(onClick = { keys.removeAt(idx) }) {
            Icon(Icons.Default.Delete, contentDescription = "Remover chave", tint = colors.error)
        }
    }
}
