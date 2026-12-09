package com.example

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fcc.memory.MAX_PROJECT_MEMORY_CODE_POINTS
import com.example.fcc.memory.MemoryEntry
import com.example.fcc.memory.MemorySnapshot
import com.example.fcc.memory.ProjectMemoryStore
import com.example.fcc.ui.ChatConversationSummary
import com.example.ui.theme.LocalFccColors
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class MemoryDialog { INFO, CLEAR }

@Composable
internal fun SettingsMemoryPage(
    store: ProjectMemoryStore,
    conversations: StateFlow<List<ChatConversationSummary>>,
    isActive: () -> Boolean,
    onBack: () -> Unit,
) {
    val colors = LocalFccColors.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val chatTitles by conversations.collectAsStateWithLifecycle()
    val projectNames = remember(chatTitles) { chatTitles.associate { it.id to it.title } }
    var snapshot by remember(store) { mutableStateOf<MemorySnapshot?>(null) }
    var loaded by remember(store) { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<MemoryDialog?>(null) }

    LaunchedEffect(store) {
        snapshot = withContext(Dispatchers.IO) { runCatching { store.snapshot() }.getOrNull() }
        loaded = true
    }

    fun mutate(failureMessage: String, operation: () -> Boolean) {
        if (!isActive() || busy) return
        busy = true
        coroutineScope.launch {
            val refreshed = withContext(Dispatchers.IO) {
                val changed = runCatching { operation() }.getOrDefault(false)
                changed to runCatching { store.snapshot() }.getOrNull()
            }
            snapshot = refreshed.second
            busy = false
            if (isActive() && (!refreshed.first || refreshed.second == null)) {
                Toast.makeText(context, failureMessage, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val state = snapshot
    Column(Modifier.fillMaxSize().testTag("app_settings_memory")) {
        SettingsPageTopBar(onBack = onBack, trailing = {
            SettingsRoundAction(Icons.Default.Info, "Sobre a memória") { dialog = MemoryDialog.INFO }
        })
        if (!loaded) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            val number = remember { NumberFormat.getIntegerInstance(Locale.forLanguageTag("pt-BR")) }
            val used = state?.used?.coerceIn(0, MAX_PROJECT_MEMORY_CODE_POINTS) ?: 0
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item(key = "intro") {
                    Column(Modifier.widthIn(max = 592.dp).fillMaxWidth().padding(horizontal = 18.dp)) {
                        SettingsPageTitle("Memória")
                        Text(
                            "Anotações que a IA pode reutilizar no mesmo projeto.",
                            color = colors.muted,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(bottom = 20.dp),
                        )
                        SettingsCard {
                            Column(Modifier.padding(15.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Capacidade", fontWeight = FontWeight.SemiBold, color = colors.textStrong)
                                    Text(
                                        if (state == null) "— / ${number.format(MAX_PROJECT_MEMORY_CODE_POINTS)} caracteres"
                                        else "${number.format(used)} / ${number.format(MAX_PROJECT_MEMORY_CODE_POINTS)} caracteres",
                                        color = colors.muted,
                                        fontSize = 14.sp,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { used.toFloat() / MAX_PROJECT_MEMORY_CODE_POINTS },
                                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(7.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = colors.info,
                                    trackColor = colors.lineStrong,
                                )
                            }
                        }
                    }
                }
                if (state == null || state.entries.isEmpty()) {
                    item(key = "empty") {
                        Column(Modifier.widthIn(max = 592.dp).fillMaxWidth().padding(horizontal = 18.dp)) {
                            Box(Modifier.padding(top = 21.dp)) {
                                SettingsCard {
                                    Text(
                                        if (state == null) "Não foi possível ler as anotações. Volte e abra a tela para tentar novamente."
                                        else "Nenhuma anotação salva ainda.",
                                        color = colors.muted,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.fillMaxWidth().padding(15.dp),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    state.entries.groupBy { it.scope }.forEach { (scope, notes) ->
                        item(key = "group:$scope") {
                            Column(Modifier.widthIn(max = 592.dp).fillMaxWidth().padding(horizontal = 18.dp)) {
                                SettingsSectionLabel(projectNames[scope]?.takeIf { it.isNotBlank() } ?: "Projeto sem título")
                            }
                        }
                        itemsIndexed(notes, key = { _, note -> "memory:${note.id}" }) { index, note ->
                            MemoryNoteRow(note, index == 0, index == notes.lastIndex, busy) {
                                if (state.entries.any { it.id == note.id && it.version == note.version }) {
                                    mutate("Não foi possível apagar a anotação. Confira se ela ainda está na lista.") {
                                        store.delete(note.id, note.version)
                                    }
                                }
                            }
                        }
                    }
                }
                if (state == null || state.entries.isNotEmpty()) {
                    item(key = "clear") {
                        Column(Modifier.widthIn(max = 592.dp).fillMaxWidth().padding(horizontal = 18.dp, vertical = 21.dp)) {
                            SettingsCard {
                                TextButton(
                                    onClick = { if (!busy) dialog = MemoryDialog.CLEAR },
                                    enabled = !busy,
                                    colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("Apagar toda a memória") }
                            }
                        }
                    }
                }
            }
        }
    }

    when (dialog.takeIf { isActive() }) {
        MemoryDialog.INFO -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Sobre a memória") },
            text = {
                Text("A memória guarda anotações em texto neste aparelho para ajudar a IA a retomar o mesmo projeto. Só as anotações relevantes seguem para o modelo quando ele consulta a memória. Ela não guarda o histórico completo nem substitui o Cofre de credenciais. Você pode apagar as anotações quando quiser.")
            },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text("Entendi") } },
        )
        MemoryDialog.CLEAR -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Apagar toda a memória?") },
            text = { Text("Isso apaga as anotações de todos os projetos. O histórico das conversas não muda.") },
            confirmButton = {
                TextButton(onClick = {
                    dialog = null
                    mutate("Não foi possível apagar toda a memória.") {
                        store.clear()
                        true
                    }
                }) { Text("Apagar tudo") }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancelar") } },
        )
        null -> Unit
    }
}

@Composable
private fun MemoryNoteRow(note: MemoryEntry, first: Boolean, last: Boolean, busy: Boolean, onDelete: () -> Unit) {
    val colors = LocalFccColors.current
    val shape = RoundedCornerShape(
        topStart = if (first) 19.dp else 0.dp,
        topEnd = if (first) 19.dp else 0.dp,
        bottomStart = if (last) 19.dp else 0.dp,
        bottomEnd = if (last) 19.dp else 0.dp,
    )
    Column(
        Modifier.widthIn(max = 592.dp).fillMaxWidth().padding(horizontal = 18.dp)
            .clip(shape).background(colors.card).border(1.dp, colors.line, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        SelectionContainer {
            Text(note.text, color = colors.textStrong, style = MaterialTheme.typography.bodyMedium)
        }
        TextButton(
            onClick = onDelete,
            enabled = !busy,
            colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
        ) { Text("Apagar anotação") }
    }
}
