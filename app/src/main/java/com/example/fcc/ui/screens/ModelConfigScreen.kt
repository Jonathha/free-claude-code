package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelFallbackEntry
import com.example.fcc.model.ReasoningPreference
import com.example.fcc.ui.components.ClaudeModelPickerDialog

@Composable
fun ModelConfigScreen(
    config: FccConfig,
    onQuickSwitchModel: (String, ReasoningPreference) -> Unit,
    onApplyModelConfig: (
        defaultModel: String,
        fableModel: String?,
        opusModel: String?,
        sonnetModel: String?,
        haikuModel: String?,
        reasoningPolicy: ReasoningPreference,
        reasoningFable: ReasoningPreference,
        reasoningOpus: ReasoningPreference,
        reasoningSonnet: ReasoningPreference,
        reasoningHaiku: ReasoningPreference,
        fallbacks: List<ModelFallbackEntry>,
        enableWebTools: Boolean,
        allowPrivateNet: Boolean,
    ) -> Unit,
) {
    var showModelPicker by remember { mutableStateOf(false) }
    val draft = rememberModelConfigDraft(config)
    val availableModels = remember(config) { config.allModelRefs() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("model_config_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ModelConfigPickerCard(config) { showModelPicker = true } }
        item { ModelConfigRoutesCard(draft, availableModels) }
        item { ModelConfigFallbackCard(draft, availableModels) }
        item { ModelConfigWebToolsCard(draft) }
        item {
            ModelConfigSaveButton {
                onApplyModelConfig(
                    draft.default.model,
                    draft.fable.model,
                    draft.opus.model,
                    draft.sonnet.model,
                    draft.haiku.model,
                    draft.default.effort,
                    draft.fable.effort,
                    draft.opus.effort,
                    draft.sonnet.effort,
                    draft.haiku.effort,
                    draft.fallbacks.toList(),
                    draft.enableWebTools,
                    draft.allowPrivateNet,
                )
            }
        }
    }

    if (showModelPicker) {
        ClaudeModelPickerDialog(
            config = config,
            onDismiss = { showModelPicker = false },
            onSelect = { modelRef, eff ->
                draft.default.model = modelRef
                draft.default.effort = eff
                onQuickSwitchModel(modelRef, eff)
            },
        )
    }
}
