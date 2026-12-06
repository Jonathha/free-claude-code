package com.example

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fcc.memory.MemorySnapshot
import com.example.fcc.memory.ProjectMemoryStore
import com.example.fcc.ui.ChatConversationSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun SettingsMemoryPage(
    store: ProjectMemoryStore,
    conversations: StateFlow<List<ChatConversationSummary>>,
    dark: Boolean,
    isActive: () -> Boolean,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val chatTitles by conversations.collectAsStateWithLifecycle()
    val projectNames = remember(chatTitles) { chatTitles.associate { it.id to it.title } }
    var template by remember { mutableStateOf<String?>(null) }
    var snapshot by remember { mutableStateOf<MemorySnapshot?>(null) }
    var loadFailed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<MemorySettingsAction?>(null) }
    var scroll by remember { mutableStateOf(0) }

    LaunchedEffect(context, store) {
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val source = context.assets.open("fcc-settings/memory.html").bufferedReader().use { it.readText() }
                source to runCatching { store.snapshot() }.getOrNull()
            }
        }
        loaded.onSuccess { (source, state) ->
            template = source
            snapshot = state
        }.onFailure { loadFailed = true }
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

    val source = template
    val state = snapshot
    Box(Modifier.fillMaxSize().testTag("app_settings_memory"), contentAlignment = Alignment.Center) {
        when {
            loadFailed -> Text("Não foi possível abrir a memória.")
            source == null -> CircularProgressIndicator()
            else -> {
                val html = remember(source, dark, state, projectNames) {
                    settingsMemoryHtml(source, dark, state ?: MemorySnapshot(0, emptyList(), 0), projectNames, unavailable = state == null)
                }
                SettingsHtmlView(html, initialScroll = { scroll }, onScroll = { scroll = it }, allowTextSelection = true, onUrl = action@{ url ->
                    if (!isActive()) return@action
                    when (val action = MemorySettingsAction.fromUrl(url)) {
                        MemorySettingsAction.Back -> onBack()
                        MemorySettingsAction.Info -> dialog = action
                        MemorySettingsAction.Clear -> if (!busy && (state == null || state.entries.isNotEmpty())) dialog = action
                        is MemorySettingsAction.Delete -> {
                            if (state?.entries?.any { it.id == action.id && it.version == action.version } == true) {
                                mutate("Não foi possível apagar a anotação. Confira se ela ainda está na lista.") {
                                    store.delete(action.id, action.version)
                                }
                            }
                        }
                        null -> Unit
                    }
                })
            }
        }
    }

    when (dialog.takeIf { isActive() }) {
        MemorySettingsAction.Info -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Sobre a memória") },
            text = {
                Text("A memória guarda anotações em texto neste aparelho para ajudar a IA a retomar o mesmo projeto. Só as anotações relevantes seguem para o modelo quando ele consulta a memória. Ela não guarda o histórico completo nem substitui o Cofre de credenciais. Você pode apagar as anotações quando quiser.")
            },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text("Entendi") } },
        )
        MemorySettingsAction.Clear -> AlertDialog(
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
        else -> Unit
    }
}
