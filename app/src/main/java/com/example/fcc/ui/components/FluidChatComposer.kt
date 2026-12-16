package com.example.fcc.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.fcc.config.PreparedImageAttachment

@Composable
fun FluidChatComposer(
    draft: String,
    onDraftChange: (String) -> Unit,
    pendingAttachment: PreparedImageAttachment?,
    isPreparingImage: Boolean,
    isStreaming: Boolean,
    isVoiceListening: Boolean = false,
    voiceLevel: Float = 0f,
    onToggleVoice: () -> Unit = {},
    onCancelVoice: () -> Unit = {},
    onSendVoice: () -> Unit = {},
    onPickImage: () -> Unit,
    onRemoveImage: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    modelLabel: String = "",
    onOpenModelPicker: () -> Unit = {},
    editFocusKey: String? = null,
    editHasImage: Boolean = false,
    editHeader: (@Composable () -> Unit)? = null,
    modelEffortLabel: String = "",
) {
    ComposerShell(
        draft = draft,
        onDraftChange = onDraftChange,
        pendingAttachment = pendingAttachment,
        isPreparingImage = isPreparingImage,
        isStreaming = isStreaming,
        isVoiceListening = isVoiceListening,
        voiceLevel = voiceLevel,
        onToggleVoice = onToggleVoice,
        onCancelVoice = onCancelVoice,
        onSendVoice = onSendVoice,
        onPickImage = onPickImage,
        onRemoveImage = onRemoveImage,
        onSend = onSend,
        onStop = onStop,
        modifier = modifier,
        modelLabel = modelLabel,
        modelEffortLabel = modelEffortLabel,
        onOpenModelPicker = onOpenModelPicker,
        editFocusKey = editFocusKey,
        editHasImage = editHasImage,
        editHeader = editHeader,
    )
}
