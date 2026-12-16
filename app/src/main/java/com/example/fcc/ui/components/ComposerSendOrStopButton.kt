package com.example.fcc.ui.components

import androidx.compose.runtime.Composable

@Composable
internal fun ComposerSendOrStopButton(
    isStreaming: Boolean,
    canSend: Boolean,
    isPreparingImage: Boolean,
    onToggleVoice: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
) {
    if (isStreaming) {
        ComposerStopButton(onStop = onStop)
    } else if (canSend || isPreparingImage) {
        ComposerSendButton(canSend = canSend, onSend = onSend)
    } else {
        ComposerVoiceStartButton(enabled = true, onClick = onToggleVoice)
    }
}
