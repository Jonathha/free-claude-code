package com.example.fcc.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelTarget
import com.example.fcc.model.ReasoningPreference
import com.example.ui.theme.LocalFccColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClaudeModelPickerDialog(
    config: FccConfig,
    onDismiss: () -> Unit,
    onSelect: (modelRef: String, effort: ReasoningPreference) -> Unit,
) {
    val colors = LocalFccColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var page by rememberSaveable { mutableIntStateOf(0) }
    var closing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val selected = config.model
    val effort = pickerEffort(config.reasoningPolicy)
    val provider = ModelTarget.fromRef(selected).providerId
    val models = remember(config, provider) { pickerModels(config, provider) }
    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            try { sheetState.hide() }
            finally {
                if (!sheetState.isVisible) onDismiss()
                else closing = false
            }
        }
    }
    fun choose(model: String, level: ReasoningPreference) {
        if (closing) return
        val actual = if (ModelTarget.fromRef(model).providerId == "deepseek_web")
            "deepseek_web/deepseek-chat" else model
        onSelect(actual, level)
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = colors.panel,
        dragHandle = null,
    ) {
        BackHandler(enabled = page != 0 && !closing) { page = 0 }
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val forward = targetState > initialState
                (slideInHorizontally(tween(220)) { if (forward) it / 5 else -it / 5 } + fadeIn(tween(180)))
                    .togetherWith(slideOutHorizontally(tween(220)) { if (forward) -it / 5 else it / 5 } + fadeOut(tween(150)))
            },
            label = "model_picker_page",
        ) { current ->
            Column(
                Modifier.fillMaxWidth().heightIn(max = 620.dp)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                fun active() = current == page && !closing
                val title = when (current) {
                    1 -> "Esforço"
                    2 -> "Mais modelos"
                    3 -> "Modelo personalizado"
                    else -> "Selecionar modelo"
                }
                PickerHeader(title, current != 0) {
                    if (active()) { if (current == 0) close() else page = 0 }
                }
                Column(
                    Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (current) {
                        1 -> PickerEffortPage(effort) { level ->
                            if (active()) { choose(selected, level); page = 0 }
                        }
                        2 -> PickerOtherModelsPage(config, selected) { model ->
                            if (active()) { choose(model, config.reasoningPolicy); page = 0 }
                        }
                        3 -> PickerCustomModelPage(provider) { model ->
                            if (active() && provider == "deepseek") { choose(model, config.reasoningPolicy); page = 0 }
                        }
                        else -> PickerMainPage(provider, models, selected, effort,
                            onModel = { if (active()) { choose(it, config.reasoningPolicy); close() } },
                            onEffort = { if (active()) page = 1 },
                            onOther = { if (active()) page = 2 }, onCustom = { if (active()) page = 3 })
                    }
                }
            }
        }
    }
}
