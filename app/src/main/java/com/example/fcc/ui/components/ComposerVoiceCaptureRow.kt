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
internal fun ComposerVoiceCaptureRow(
    voiceLevel: Float,
    canSend: Boolean,
    onCancel: () -> Unit,
    onStop: () -> Unit,
    onSend: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ComposerVoiceControlButton(action = "cancel", onClick = onCancel)
        Spacer(modifier = Modifier.width(8.dp))
        ComposerVoiceDots(voiceLevel, modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.width(8.dp))
        ComposerVoiceControlButton(action = "stop", onClick = onStop)
        Spacer(modifier = Modifier.width(6.dp))
        ComposerVoiceControlButton(action = "send", enabled = canSend, onClick = onSend)
    }
}
