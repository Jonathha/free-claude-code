package com.example.fcc.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ChatGptCardHeader(chatGptConnected: Boolean, email: String) {
    val colors = LocalFccColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "ChatGPT (OpenAI)",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textStrong,
            )
            AnimatedContent(
                targetState = chatGptConnected,
                transitionSpec = {
                    fadeIn(tween(ConnectCardMotionMillis)) togetherWith fadeOut(tween(ConnectCardMotionMillis / 2)) using
                        SizeTransform { _, _ -> tween(ConnectCardMotionMillis, easing = FastOutSlowInEasing) }
                },
                label = "chatgpt_card_status",
            ) { connected ->
                Text(
                    text = if (connected) {
                        "Conectado${email.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()}"
                    } else {
                        "Conecte sua conta OpenAI via login web OAuth"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (connected) colors.accent else colors.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        AnimatedVisibility(
            visible = chatGptConnected,
            enter = fadeIn(tween(ConnectCardMotionMillis)) + scaleIn(tween(ConnectCardMotionMillis), initialScale = 0.6f),
            exit = fadeOut(tween(ConnectCardMotionMillis / 2)) + scaleOut(tween(ConnectCardMotionMillis / 2), targetScale = 0.6f),
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Conectado",
                tint = colors.accent,
            )
        }
    }
}
