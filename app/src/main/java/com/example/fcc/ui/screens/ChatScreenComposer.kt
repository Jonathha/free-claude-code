package com.example.fcc.ui.screens

import androidx.compose.runtime.Composable
import com.example.fcc.config.PreparedImageAttachment
import com.example.fcc.ui.components.FluidChatComposer

@Composable
internal fun ChatScreenComposer(
    draft: String,
    onDraftChange: (String) -> Unit,
    pendingAttachment: PreparedImageAttachment?,
    isPreparingImage: Boolean,
    isStreaming: Boolean,
    isVoiceListening: Boolean,
    voiceLevel: Float,
    onToggleVoice: () -> Unit,
    onPickImage: () -> Unit,
    onRemoveImage: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modelLabel: String = "",
    onOpenModelPicker: () -> Unit = {},
) {
    FluidChatComposer(
        draft = draft,
        onDraftChange = onDraftChange,
        pendingAttachment = pendingAttachment,
        isPreparingImage = isPreparingImage,
        isStreaming = isStreaming,
        isVoiceListening = isVoiceListening,
        voiceLevel = voiceLevel,
        onToggleVoice = onToggleVoice,
        onPickImage = onPickImage,
        onRemoveImage = onRemoveImage,
        onSend = onSend,
        onStop = onStop,
        modelLabel = modelLabel,
        onOpenModelPicker = onOpenModelPicker,
    )
}
