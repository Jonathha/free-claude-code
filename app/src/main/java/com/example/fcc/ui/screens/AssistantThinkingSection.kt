package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.components.ChatActivityClock
import com.example.fcc.ui.components.ExclusiveGeneratingIndicator
import com.example.ui.theme.LocalFccColors

@Composable
internal fun AssistantThinkingSection(message: ChatUiMessage) {
    val colors = LocalFccColors.current
    if (message.thinking.isNotBlank()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (message.isStreaming && message.text.isBlank() && message.agentSteps.isEmpty()) {
                ExclusiveGeneratingIndicator()
            } else {
                ChatActivityClock(tint = colors.muted)
            }
            Text(
                text = if (message.isStreaming && message.text.isBlank()) "Pensando..." else "Análise concluída",
                style = MaterialTheme.typography.labelMedium,
                color = colors.muted,
            )
        }
    }
}
