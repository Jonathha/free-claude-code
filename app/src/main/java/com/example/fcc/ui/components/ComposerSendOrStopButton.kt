package com.example.fcc.ui.components

import androidx.compose.runtime.Composable

@Composable
internal fun ComposerSendOrStopButton(
    isStreaming: Boolean,
    canSend: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
) {
    if (isStreaming) {
        ComposerStopButton(onStop = onStop)
    } else {
        ComposerSendButton(canSend = canSend, onSend = onSend)
    }
}
