package com.example.fcc.ui.screens

import androidx.compose.runtime.Composable
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.components.AgentBackgroundStatusBar

@Composable
internal fun AssistantThinkingSection(message: ChatUiMessage, onOpenSummary: () -> Unit) {
    if (message.thinking.isNotBlank()) {
        AgentBackgroundStatusBar(
            steps = emptyList(), activePhase = message.activePhase,
            activePhaseLabel = if (message.isStreaming) "Pensando" else "Análise concluída",
            isStreaming = message.isStreaming, onClick = onOpenSummary,
        )
    }
}
