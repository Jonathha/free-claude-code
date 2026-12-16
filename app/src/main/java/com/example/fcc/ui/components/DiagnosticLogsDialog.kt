package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.fcc.diagnostics.DiagnosticLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun DiagnosticLogsDialog(onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var logs by remember { mutableStateOf(emptyList<String>()) }
    var clearing by remember { mutableStateOf(false) }
    var clearFailed by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(clearing, lifecycle) {
        if (clearing) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            DiagnosticLog.changes.collect {
                logs = withContext(Dispatchers.IO) { DiagnosticLog.snapshot() }
                delay(1000)
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Logs do aplicativo") },
        text = {
            if (clearing) Text("Apagando logs…")
            else if (clearFailed) Text("Não foi possível apagar todos os logs. Tente novamente.")
            else if (logs.isEmpty()) Text("Nenhum evento importante registrado.")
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
            Row {
                TextButton(enabled = !clearing && (logs.isNotEmpty() || clearFailed), onClick = {
                    clearing = true
                    clearFailed = false
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            val cleared = DiagnosticLog.clear()
                            cleared to DiagnosticLog.snapshot()
                        }
                        logs = result.second
                        clearFailed = !result.first
                        clearing = false
                    }
                }) { Text("Apagar") }
                TextButton(enabled = !clearing && logs.isNotEmpty(), onClick = {
                    clipboard.setText(AnnotatedString(logs.asReversed().joinToString("\n")))
                }) { Text("Copiar") }
            }
        },
    )
}
