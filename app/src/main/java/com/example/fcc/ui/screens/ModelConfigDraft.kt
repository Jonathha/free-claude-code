package com.example.fcc.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelFallbackEntry
import com.example.fcc.model.ReasoningPreference

internal class ModelConfigRoute(modelState: MutableState<String>, effortState: MutableState<ReasoningPreference>) {
    var model by modelState
    var effort by effortState
}

internal class ModelConfigDraft(
    val default: ModelConfigRoute,
    val fable: ModelConfigRoute,
    val opus: ModelConfigRoute,
    val sonnet: ModelConfigRoute,
    val haiku: ModelConfigRoute,
    val fallbacks: SnapshotStateList<ModelFallbackEntry>,
    webToolsState: MutableState<Boolean>,
    privateNetState: MutableState<Boolean>,
    newFallbackModelState: MutableState<String>,
    newFallbackKeyNumState: MutableState<Int>,
    newFallbackEffortState: MutableState<ReasoningPreference>,
) {
    var enableWebTools by webToolsState
    var allowPrivateNet by privateNetState
    var newFallbackModel by newFallbackModelState
    var newFallbackKeyNum by newFallbackKeyNumState
    var newFallbackEffort by newFallbackEffortState
}

@Composable
internal fun rememberModelConfigDraft(config: FccConfig): ModelConfigDraft {
    val default = rememberModelConfigRoute(config.model, config.reasoningPolicy)
    val fable = rememberModelConfigRoute(config.modelFable.orEmpty(), config.reasoningFable, config.modelFable)
    val opus = rememberModelConfigRoute(config.modelOpus.orEmpty(), config.reasoningOpus, config.modelOpus)
    val sonnet = rememberModelConfigRoute(config.modelSonnet.orEmpty(), config.reasoningSonnet, config.modelSonnet)
    val haiku = rememberModelConfigRoute(config.modelHaiku.orEmpty(), config.reasoningHaiku, config.modelHaiku)
    val fallbacks = remember(config.modelFallbacks) {
        mutableStateListOf<ModelFallbackEntry>().apply { addAll(config.modelFallbacks) }
    }
    val webTools = remember(config.enableWebServerTools) { mutableStateOf(config.enableWebServerTools) }
    val privateNet = remember(config.webFetchAllowPrivateNetworks) { mutableStateOf(config.webFetchAllowPrivateNetworks) }
    val newFallbackModel = remember { mutableStateOf("") }
    val newFallbackKeyNum = remember { mutableStateOf(1) }
    val newFallbackEffort = remember { mutableStateOf(ReasoningPreference.INHERIT) }
    return remember(default, fable, opus, sonnet, haiku, fallbacks, webTools, privateNet,
        newFallbackModel, newFallbackKeyNum, newFallbackEffort) {
        ModelConfigDraft(default, fable, opus, sonnet, haiku, fallbacks, webTools, privateNet,
            newFallbackModel, newFallbackKeyNum, newFallbackEffort)
    }
}

@Composable
private fun rememberModelConfigRoute(
    model: String,
    effort: ReasoningPreference,
    modelKey: String? = model,
): ModelConfigRoute {
    val modelState = remember(modelKey) { mutableStateOf(model) }
    val effortState = remember(effort) { mutableStateOf(effort) }
    return remember(modelState, effortState) { ModelConfigRoute(modelState, effortState) }
}
