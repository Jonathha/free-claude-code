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
    var page by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf(config.model) }
    var effort by remember { mutableStateOf(pickerEffort(config.reasoningPolicy)) }
    val provider = ModelTarget.fromRef(selected).providerId
    val models = remember(config, provider) { pickerModels(config, provider) }
    fun choose(model: String, level: ReasoningPreference) {
        selected = model
        effort = level
        onSelect(model, level)
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = colors.panel,
        dragHandle = null,
    ) {
        BackHandler(enabled = page != 0) { page = 0 }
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
                    .verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (current) {
                    1 -> PickerEffortPage(effort, { page = 0 }) { level ->
                        choose(selected, level)
                        page = 0
                    }
                    2 -> PickerOtherModelsPage(config, selected, { page = 0 }) { model ->
                        choose(model, effort)
                        page = 0
                    }
                    3 -> PickerCustomModelPage(provider, { page = 0 }) { model ->
                        choose(model, effort)
                        page = 0
                    }
                    else -> PickerMainPage(provider, models, selected, effort, onDismiss,
                        onModel = { choose(it, effort) }, onEffort = { page = 1 },
                        onOther = { page = 2 }, onCustom = { page = 3 })
                }
            }
        }
    }
}
