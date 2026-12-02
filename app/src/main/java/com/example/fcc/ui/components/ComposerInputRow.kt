package com.example.fcc.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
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
    var focused by remember { mutableStateOf(false) }
    // Ao tocar no campo, a área de texto se abre suavemente; fora dele, fica compacta.
    val textMinHeight by animateDpAsState(
        targetValue = if (focused || draft.isNotEmpty() || isVoiceListening) 64.dp else 48.dp,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "composer_text_min_height",
    )
    Column(modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.hasFocus }) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            ComposerTextField(
                draft = draft,
                onDraftChange = onDraftChange,
                isVoiceListening = isVoiceListening,
                canSend = canSend,
                isStreaming = isStreaming,
                onSend = onSend,
                minHeight = textMinHeight,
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
