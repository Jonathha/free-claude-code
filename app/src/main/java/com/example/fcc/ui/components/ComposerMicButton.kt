package com.example.fcc.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun ComposerMicButton(
    isVoiceListening: Boolean,
    voiceLevel: Float,
    isStreaming: Boolean,
    onToggleVoice: () -> Unit,
) {
    val micPulseScale by animateFloatAsState(
        targetValue = if (isVoiceListening) 1f + (voiceLevel.coerceIn(0f, 1f) * 0.24f) else 1f,
        animationSpec = tween(90),
        label = "mic_pulse_scale",
    )
    Box(
        modifier = Modifier.padding(bottom = 1.dp).minimumInteractiveComponentSize().size(38.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (isVoiceListening) {
            ComposerMicPulse(scale = micPulseScale)
        }
        ComposerMicToggle(
            isVoiceListening = isVoiceListening,
            isStreaming = isStreaming,
            onToggleVoice = onToggleVoice,
        )
    }
}
