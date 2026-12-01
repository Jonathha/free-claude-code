package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun ComposerInputRow(
    canSend: Boolean,
    draft: String,
    onDraftChange: (String) -> Unit,
    isStreaming: Boolean,
    isPreparingImage: Boolean,
    isVoiceListening: Boolean,
    voiceLevel: Float,
    onToggleVoice: () -> Unit,
    onPickImage: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        ComposerPlusButton(
            isStreaming = isStreaming,
            isPreparingImage = isPreparingImage,
            onPickImage = onPickImage,
        )
        Spacer(modifier = Modifier.width(6.dp))
        ComposerTextField(
            draft = draft,
            onDraftChange = onDraftChange,
            isVoiceListening = isVoiceListening,
            canSend = canSend,
            isStreaming = isStreaming,
            onSend = onSend,
        )
        Spacer(modifier = Modifier.width(6.dp))
        ComposerMicButton(
            isVoiceListening = isVoiceListening,
            voiceLevel = voiceLevel,
            isStreaming = isStreaming,
            onToggleVoice = onToggleVoice,
        )
        Spacer(modifier = Modifier.width(6.dp))
        ComposerSendOrStopButton(isStreaming = isStreaming, canSend = canSend, onSend = onSend, onStop = onStop)
    }
}
