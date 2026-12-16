package com.example.fcc.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.components.AgentSummaryBottomSheet

@Composable
internal fun ChatScreenSummarySheet(
    messages: List<ChatUiMessage>,
    summaryTargetMessageId: String?,
    onDismiss: () -> Unit,
) {
    val summaryMessage = remember(messages, summaryTargetMessageId) {
        messages.firstOrNull { it.id == summaryTargetMessageId }
    }
    if (summaryMessage != null) {
        AgentSummaryBottomSheet(
            steps = remember(summaryMessage.text, summaryMessage.agentSteps) {
                summaryProgressSteps(summaryMessage.text, summaryMessage.agentSteps)
            },
            activePhase = summaryMessage.activePhase,
            activePhaseLabel = summaryMessage.activePhaseLabel,
            isStreaming = summaryMessage.isStreaming,
            onDismiss = onDismiss,
        )
    }
}
