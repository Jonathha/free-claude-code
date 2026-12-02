package com.example.fcc.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ComposerMicToggle(
    isVoiceListening: Boolean,
    isStreaming: Boolean,
    onToggleVoice: () -> Unit,
) {
    val colors = LocalFccColors.current
    // Parado: só o ícone, sem fundo (visual limpo). Ouvindo: círculo cheio que muda suavemente.
    val bg by animateColorAsState(
        targetValue = if (isVoiceListening) colors.orange else Color.Transparent,
        animationSpec = tween(180),
        label = "mic_bg",
    )
    val iconTint by animateColorAsState(
        targetValue = if (isVoiceListening) Color.White else colors.textStrong,
        animationSpec = tween(180),
        label = "mic_tint",
    )
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(enabled = !isStreaming, onClick = onToggleVoice)
            .semantics {
                contentDescription = if (isVoiceListening) "Parar ditado por voz" else "Ditado por voz"
            }
            .testTag("composer_mic_button"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isVoiceListening) Icons.Default.Stop else Icons.Default.Mic,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp),
        )
    }
}
