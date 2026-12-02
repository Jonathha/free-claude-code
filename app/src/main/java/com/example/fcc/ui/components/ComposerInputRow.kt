package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
    modelLabel: String = "",
    onOpenModelPicker: () -> Unit = {},
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            ComposerTextField(
                draft = draft,
                onDraftChange = onDraftChange,
                isVoiceListening = isVoiceListening,
                canSend = canSend,
                isStreaming = isStreaming,
                onSend = onSend,
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ComposerPlusButton(
                isStreaming = isStreaming,
                isPreparingImage = isPreparingImage,
                onPickImage = onPickImage,
            )
            Box(
                modifier = Modifier.weight(1f).padding(start = 4.dp, end = 4.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (modelLabel.isNotBlank()) {
                    ComposerModelChip(
                        label = modelLabel,
                        enabled = !isStreaming,
                        onClick = onOpenModelPicker,
                    )
                }
            }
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
}
