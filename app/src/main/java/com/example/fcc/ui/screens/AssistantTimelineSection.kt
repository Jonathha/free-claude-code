package com.example.fcc.ui.screens

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.AgentPhase
import com.example.fcc.agent.AgentStepRecord
import com.example.fcc.agent.AgentStepStatus
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.components.AgentBackgroundStatusBar
import com.example.fcc.ui.components.ChatMarkdownContent

internal sealed interface AssistantTimelineItem {
    data class Text(val text: String) : AssistantTimelineItem
    data class Activity(val steps: List<AgentStepRecord>) : AssistantTimelineItem
}

/**
 * Intercala o texto da resposta com os passos do agente na ordem real em que aconteceram.
 * Passos consecutivos sem texto visível entre eles ficam agrupados em uma única linha de atividade.
 */
internal fun buildAssistantTimeline(
    text: String,
    steps: List<AgentStepRecord>,
): List<AssistantTimelineItem> {
    val items = mutableListOf<AssistantTimelineItem>()
    var cursor = 0
    var group = mutableListOf<AgentStepRecord>()

    fun flushGroup() {
        if (group.isNotEmpty()) {
            items += AssistantTimelineItem.Activity(group.toList())
            group = mutableListOf()
        }
    }

    for (step in steps) {
        val offset = step.textOffset.coerceIn(cursor, text.length)
        if (offset > cursor) {
            val chunk = text.substring(cursor, offset).trim('\n', '\r')
            if (chunk.isNotBlank()) {
                flushGroup()
                items += AssistantTimelineItem.Text(chunk)
            }
            cursor = offset
        }
        group += step
    }
    flushGroup()

    val tail = text.substring(cursor).trim('\n', '\r')
    if (tail.isNotBlank()) items += AssistantTimelineItem.Text(tail)
    return items
}

@Composable
internal fun AssistantTimelineSection(
    message: ChatUiMessage,
    onOpenSummary: () -> Unit,
    onSelectText: (() -> Unit)? = null,
) {
    val items = remember(message.text, message.agentSteps) {
        buildAssistantTimeline(message.text, message.agentSteps)
    }
    val selectText = rememberUpdatedState(onSelectText)
    val textLongPress = if (!message.isStreaming && onSelectText != null) {
        Modifier.pointerInput(message.id) {
            detectTapGestures(onLongPress = { selectText.value?.invoke() })
        }
    } else Modifier
    // Indicador de atividade só existe quando a IA realmente usou ferramenta (há passos).
    val showTail = message.isStreaming &&
        message.agentSteps.isNotEmpty() &&
        message.agentSteps.none { it.status == AgentStepStatus.RUNNING } &&
        message.activePhase != AgentPhase.IDLE &&
        message.activePhase != AgentPhase.STREAMING_FINAL

    if (items.isEmpty() && !showTail) return

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items.forEach { item ->
            when (item) {
                is AssistantTimelineItem.Text -> ChatMarkdownContent(
                    text = item.text,
                    modifier = textLongPress,
                    isStreaming = message.isStreaming,
                )
                is AssistantTimelineItem.Activity -> {
                    val running = message.isStreaming &&
                        item.steps.any { it.status == AgentStepStatus.RUNNING }
                    AgentBackgroundStatusBar(
                        steps = item.steps,
                        activePhase = message.activePhase,
                        activePhaseLabel = item.steps.lastOrNull { it.status == AgentStepStatus.RUNNING }?.title.orEmpty(),
                        isStreaming = running,
                        onClick = onOpenSummary,
                    )
                }
            }
        }
        if (showTail) {
            AgentBackgroundStatusBar(
                steps = emptyList(),
                activePhase = message.activePhase,
                activePhaseLabel = message.activePhaseLabel,
                isStreaming = true,
                onClick = onOpenSummary,
            )
        }
    }
}
