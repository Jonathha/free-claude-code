package com.example.fcc.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.fcc.diagnostics.DiagnosticLog
import com.example.ui.theme.LocalFccColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.withContext

@Composable
internal fun DeepSeekLiveInspectorDialog(onDismiss: () -> Unit) {
    val colors = LocalFccColors.current
    val context = LocalContext.current
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    var logs by remember { mutableStateOf(emptyList<String>()) }
    var showLogsTab by remember { mutableStateOf(false) }
    var reloadRequest by remember { mutableIntStateOf(0) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            DiagnosticLog.changes.collect {
                logs = withContext(Dispatchers.IO) {
                    DiagnosticLog.snapshot().filter { it.contains(" DeepSeek-Web — ") }.take(300)
                }
                delay(1000)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = colors.bg) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(color = colors.panel, tonalElevation = 3.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "DeepSeek Web Inspector",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textStrong,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = { showLogsTab = !showLogsTab },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (showLogsTab) colors.info else colors.panel,
                                contentColor = if (showLogsTab) colors.bg else colors.textStrong,
                            ),
                        ) {
                            Text(if (showLogsTab) "Ver Web" else "Ver Logs (${logs.size})")
                        }
                        if (!showLogsTab) {
                            IconButton(onClick = { reloadRequest++ }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Recarregar página", tint = colors.textStrong)
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Fechar", tint = colors.textStrong)
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    DeepSeekSessionWebView(
                        modifier = Modifier.fillMaxSize()
                            .alpha(if (showLogsTab) 0f else 1f)
                            .then(if (showLogsTab) Modifier.clearAndSetSemantics { } else Modifier),
                        inspector = true,
                        reloadRequest = reloadRequest,
                    )
                    if (showLogsTab) {
                        Column(
                            modifier = Modifier.fillMaxSize().background(colors.bg)
                                .pointerInput(Unit) {
                                    awaitPointerEventScope { while (true) awaitPointerEvent() }
                                }.padding(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    enabled = logs.isNotEmpty(),
                                    onClick = {
                                        clipboard?.setPrimaryClip(
                                            ClipData.newPlainText("DeepSeek Inspector Logs", logs.asReversed().joinToString("\n"))
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.info),
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" Copiar logs")
                                }
                            }
                            HorizontalDivider(color = colors.line)
                            if (logs.isEmpty()) {
                                Text("Nenhum evento do DeepSeek registrado.", color = colors.textStrong)
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize().padding(top = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    items(logs) { entry ->
                                        Text(
                                            text = entry,
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                            color = colors.textStrong,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
