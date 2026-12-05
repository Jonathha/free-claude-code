package com.example.fcc.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.fcc.config.PreparedImageAttachment
import com.example.fcc.ui.components.FluidChatComposer

@Composable
internal fun ChatScreenComposer(
    externalVoiceText: String?,
    onManualDraftEditDuringVoice: (String) -> Unit,
    pendingAttachment: PreparedImageAttachment?,
    isPreparingImage: Boolean,
    isStreaming: Boolean,
    isVoiceListening: Boolean,
    voiceLevel: Float,
    onToggleVoice: (String) -> Unit,
    onPickImage: () -> Unit,
    onRemoveImage: () -> Unit,
    onSend: (String) -> Unit,
    onStop: () -> Unit,
    modelLabel: String = "",
    onOpenModelPicker: () -> Unit = {},
) {
    var draft by rememberSaveable { mutableStateOf("") }
    var draftBeforeVoice by rememberSaveable { mutableStateOf("") }
    var ignoreLateVoiceText by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(externalVoiceText) {
        if (externalVoiceText != null && !ignoreLateVoiceText) draft = externalVoiceText
    }
    FluidChatComposer(
        draft = draft,
        onDraftChange = { text ->
            if (isVoiceListening && text != externalVoiceText) onManualDraftEditDuringVoice(text)
            draft = text
        },
        pendingAttachment = pendingAttachment,
        isPreparingImage = isPreparingImage,
        isStreaming = isStreaming,
        isVoiceListening = isVoiceListening,
        voiceLevel = voiceLevel,
        onToggleVoice = {
            if (!isVoiceListening) {
                draftBeforeVoice = draft
                ignoreLateVoiceText = false
            }
            onToggleVoice(draft)
        },
        onCancelVoice = {
            ignoreLateVoiceText = true
            if (isVoiceListening) onManualDraftEditDuringVoice(draftBeforeVoice)
            draft = draftBeforeVoice
        },
        onSendVoice = {
            ignoreLateVoiceText = true
            if (isVoiceListening) onManualDraftEditDuringVoice(draft)
            if ((draft.isNotBlank() || pendingAttachment != null) && !isStreaming && !isPreparingImage) {
                val prompt = draft
                draft = ""
                onSend(prompt)
            }
        },
        onPickImage = onPickImage,
        onRemoveImage = onRemoveImage,
        onSend = {
            if ((draft.isNotBlank() || pendingAttachment != null) && !isStreaming && !isPreparingImage) {
                val prompt = draft
                draft = ""
                onSend(prompt)
            }
        },
        onStop = onStop,
        modelLabel = modelLabel,
        onOpenModelPicker = onOpenModelPicker,
    )
}
