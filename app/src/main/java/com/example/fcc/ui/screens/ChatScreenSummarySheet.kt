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
            steps = remember(summaryMessage.text, summaryMessage.agentSteps, summaryMessage.isStreaming, summaryMessage.thinking) {
                summaryProgressSteps(summaryMessage.text, summaryMessage.agentSteps).ifEmpty {
                    if (!summaryMessage.isStreaming && summaryMessage.thinking.isNotBlank()) listOf(
                        com.example.fcc.agent.AgentStepRecord(id = summaryMessage.id + ":thinking",
                            title = "Análise concluída", status = com.example.fcc.agent.AgentStepStatus.DONE),
                    ) else emptyList()
                }
            },
            activePhase = summaryMessage.activePhase,
            activePhaseLabel = summaryMessage.activePhaseLabel,
            isStreaming = summaryMessage.isStreaming,
            onDismiss = onDismiss,
        )
    }
}
