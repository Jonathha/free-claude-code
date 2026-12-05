package com.example.fcc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
internal fun ComposerVoiceControlButton(
    action: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = LocalFccColors.current
    val send = action == "send"
    val icon = when (action) {
        "cancel" -> Icons.Default.Close
        "send" -> Icons.Default.ArrowUpward
        else -> Icons.Default.Stop
    }
    val label = when (action) {
        "cancel" -> "Cancelar ditado"
        "send" -> "Enviar texto ditado"
        else -> "Parar ditado"
    }
    Box(
        modifier = Modifier.minimumInteractiveComponentSize().size(42.dp)
            .clip(CircleShape)
            .background(if (send) colors.orange else colors.panelStrong)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label }
            .testTag("composer_voice_$action"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = icon, contentDescription = null,
            tint = if (send) Color.White else colors.textStrong,
            modifier = Modifier.size(if (send) 23.dp else 21.dp))
    }
}
