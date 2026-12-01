package com.example.fcc.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
) {
        FluidChatComposer(
            draft = draft,
            onDraftChange = { newText ->
                if (isVoiceListening && newText != externalVoiceText) {
                    onManualDraftEditDuringVoice(newText)
                }
                draft = newText
            },
            pendingAttachment = pendingAttachment,
            isPreparingImage = isPreparingImage,
            isStreaming = isStreaming,
            isVoiceListening = isVoiceListening,
            voiceLevel = voiceLevel,
            onToggleVoice = { onToggleVoice(draft) },
            onPickImage = {
                imagePickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onRemoveImage = onRemovePendingImage,
            onSend = submitCurrentMessage,
            onStop = onStopStreaming,
        )
}
