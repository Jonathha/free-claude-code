package com.example.fcc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
        Box(modifier = Modifier.size(44.dp).clip(CircleShape).background(colors.accentMuted), contentAlignment = Alignment.Center) {
            Icon(imageVector = Icons.Default.Bolt, contentDescription = null, tint = colors.accent)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "ChatGPT (OpenAI)",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textStrong,
            )
            Text(
                text = if (chatGptConnected) {
                    "Conectado${email.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()}"
                } else {
                    "Conecte sua conta OpenAI via login web OAuth"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (chatGptConnected) colors.accent else colors.muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (chatGptConnected) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Conectado",
                tint = colors.accent,
            )
        }
    }
}
