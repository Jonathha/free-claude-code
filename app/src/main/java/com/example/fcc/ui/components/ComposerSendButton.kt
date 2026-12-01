package com.example.fcc.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ComposerSendButton(canSend: Boolean, onSend: () -> Unit) {
    val colors = LocalFccColors.current
    val sendBg by animateColorAsState(
        targetValue = if (canSend) colors.textStrong else colors.panelStrong,
        animationSpec = tween(160),
        label = "send_btn_bg",
    )
    Box(
        modifier = Modifier
            .padding(bottom = 1.dp)
            .minimumInteractiveComponentSize()
            .size(38.dp)
            .clip(CircleShape)
            .background(sendBg)
            .clickable(enabled = canSend, onClick = onSend)
            .semantics { contentDescription = "Enviar mensagem" }
            .testTag("chat_send_button"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Send,
            contentDescription = null,
            tint = if (canSend) colors.bg else colors.muted,
            modifier = Modifier.size(17.dp),
        )
    }
}
