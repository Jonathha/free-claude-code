package com.example.fcc.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ModelPickerHeader(onDismiss: () -> Unit) {
    val colors = LocalFccColors.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f)) {
            Text("Selecionar modelo (/model)", style = MaterialTheme.typography.titleLarge, color = colors.textStrong)
            Text("Troca de modelo imediata sem reiniciar o proxy.", style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Fechar seletor") }
    }
}
