package com.example.fcc.ui.screens

import androidx.compose.runtime.Composable
import com.example.fcc.agent.AgentPhase
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.components.AgentBackgroundStatusBar

@Composable
internal fun AssistantActivitySection(
    message: ChatUiMessage,
    waitingFirstToken: Boolean,
    onOpenSummary: () -> Unit,
) {
            // Discreet inline background activity bar ("••• Publicando um artefato >")
            val hasActivityToShow = message.agentSteps.isNotEmpty() ||
                (message.isStreaming &&
                    message.activePhase != AgentPhase.IDLE &&
                    message.activePhase != AgentPhase.STREAMING_FINAL &&
                    !waitingFirstToken)
            if (hasActivityToShow) {
                AgentBackgroundStatusBar(
                    steps = message.agentSteps,
                    activePhase = message.activePhase,
                    activePhaseLabel = message.activePhaseLabel,
                    isStreaming = message.isStreaming,
                    onClick = onOpenSummary,
                )
            }
}
