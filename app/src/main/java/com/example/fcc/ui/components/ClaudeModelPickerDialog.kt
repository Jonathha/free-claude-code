package com.example.fcc.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ReasoningPreference
import com.example.ui.theme.LocalFccColors

@Composable
fun ClaudeModelPickerDialog(
    config: FccConfig,
    onDismiss: () -> Unit,
    onSelect: (modelRef: String, effort: ReasoningPreference) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var selectedModel by remember { mutableStateOf(config.model) }
    var selectedEffort by remember { mutableStateOf(config.reasoningPolicy) }
    val tierEntries = remember(config) {
        listOfNotNull(
            "Padrão" to config.model,
            config.modelFable?.let { "Fable" to it },
            config.modelOpus?.let { "Opus" to it },
            config.modelSonnet?.let { "Sonnet" to it },
            config.modelHaiku?.let { "Haiku" to it },
        )
    }
    val allModels = remember(config, search) {
        val q = search.trim().lowercase()
        config.allModelRefs().filter { q.isEmpty() || it.lowercase().contains(q) }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ModelPickerDialogSurface(
            search, { search = it }, tierEntries, allModels, selectedModel, { selectedModel = it },
            selectedEffort, { selectedEffort = it }, onDismiss,
        ) { onSelect(selectedModel, selectedEffort); onDismiss() }
    }
}
