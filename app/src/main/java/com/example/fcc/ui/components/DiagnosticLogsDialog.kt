package com.example.fcc.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.fcc.diagnostics.DiagnosticLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

@Composable
internal fun DiagnosticLogsDialog(onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val logs by produceState(initialValue = emptyList<String>()) {
        while (isActive) {
            value = withContext(Dispatchers.IO) { DiagnosticLog.snapshot() }
            delay(1000)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Logs do aplicativo") },
        text = {
            if (logs.isEmpty()) Text("Nenhum evento importante registrado.")
            else SelectionContainer {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                    items(logs) { entry ->
                        Text(entry, style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = if ("] ERROR " in entry) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        },
        dismissButton = {
            TextButton(enabled = logs.isNotEmpty(), onClick = {
                clipboard.setText(AnnotatedString(logs.asReversed().joinToString("\n")))
            }) { Text("Copiar") }
        },
    )
}
