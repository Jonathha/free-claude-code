package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.fcc.model.FccConfig
import com.example.ui.theme.LocalFccColors
import kotlinx.coroutines.launch

@Composable
internal fun SettingsPersonalizationPage(
    customization: String,
    onBack: () -> Unit,
    onSave: suspend (String) -> Boolean,
) {
    val colors = LocalFccColors.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var draft by rememberSaveable(customization, stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(customization)) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().testTag("settings_personalization")) {
        SettingsNativeHeader(title = "Personalização", onBack = onBack, onSave = {
            if (!saving) {
                focus.clearFocus()
                saving = true
                scope.launch {
                    val saved = onSave(draft.text)
                    saving = false
                    failed = !saved
                    if (saved) onBack()
                }
            }
        })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp)) {
            Text("Comportamento", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Defina como a IA deve responder, sem mudar o que ela pode acessar.",
                color = colors.muted,
                modifier = Modifier.padding(top = 6.dp, bottom = 18.dp),
            )
            OutlinedTextField(
                value = draft,
                onValueChange = {
                    val limit = FccConfig.AGENT_CUSTOMIZATION_MAX_CHARS
                    draft = if (it.text.length <= limit) it else it.copy(
                        text = it.text.take(limit),
                        selection = TextRange(it.selection.start.coerceAtMost(limit), it.selection.end.coerceAtMost(limit)),
                        composition = null,
                    )
                    failed = false
                },
                enabled = !saving,
                isError = failed,
                supportingText = if (failed) ({ Text("Não foi possível salvar. Tente novamente.") }) else null,
                modifier = Modifier.fillMaxWidth().testTag("settings_customization_field"),
                shape = RoundedCornerShape(22.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.card,
                    unfocusedContainerColor = colors.card,
                    focusedBorderColor = colors.info,
                    unfocusedBorderColor = colors.lineStrong,
                ),
                label = { Text("Como a IA responde") },
                placeholder = { Text("Ex.: Responda direto e use exemplos curtos.") },
                minLines = 6,
                maxLines = 12,
            )
        }
    }
}
