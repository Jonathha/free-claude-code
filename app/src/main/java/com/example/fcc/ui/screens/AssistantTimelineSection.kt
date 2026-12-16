package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.AgentPhase
import com.example.fcc.agent.AgentStepRecord
import com.example.fcc.agent.AgentStepStatus
import com.example.fcc.agent.ResearchCitation
import com.example.fcc.agent.markdownWithResearchCitations
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.components.AgentBackgroundStatusBar
import com.example.fcc.ui.components.ChatMarkdownContent
import com.example.fcc.ui.components.LruMemo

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
    citations: List<ResearchCitation> = emptyList(),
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
            val chunk = markdownWithResearchCitations(text, citations, cursor, offset).trim('\n', '\r')
            if (chunk.isNotBlank()) {
                flushGroup()
                items += AssistantTimelineItem.Text(chunk)
            }
            cursor = offset
        }
        group += step
    }
    flushGroup()

    val tail = markdownWithResearchCitations(text, citations, cursor).trim('\n', '\r')
    if (tail.isNotBlank()) items += AssistantTimelineItem.Text(tail)
    return items
}

private data class TimelineKey(val text: String, val steps: List<AgentStepRecord>, val citations: List<ResearchCitation>)
private val assistantTimelineMemo = LruMemo<TimelineKey, List<AssistantTimelineItem>>(maxEntries = 32)

internal fun cachedAssistantTimeline(
    text: String, steps: List<AgentStepRecord>, citations: List<ResearchCitation> = emptyList(),
): List<AssistantTimelineItem> =
    assistantTimelineMemo.getOrPut(TimelineKey(text, steps, citations)) { buildAssistantTimeline(text, steps, citations) }

@Composable
internal fun AssistantTimelineSection(
    message: ChatUiMessage,
    onOpenSummary: () -> Unit,
) {
    val items = remember(message.text, message.agentSteps, message.researchCitations, message.isStreaming) {
        if (message.isStreaming) buildAssistantTimeline(message.text, message.agentSteps, message.researchCitations)
        else cachedAssistantTimeline(message.text, message.agentSteps, message.researchCitations)
    }
    // Uma atualização intermediária pode preceder a primeira etapa registrada.
    val showTail = message.isStreaming &&
        (message.agentSteps.isNotEmpty() || (message.text.isNotBlank() &&
            message.activePhase in setOf(AgentPhase.CONTINUING_TASK, AgentPhase.PLANNING_STEP))) &&
        message.agentSteps.none { it.status == AgentStepStatus.RUNNING } &&
        message.activePhase != AgentPhase.IDLE &&
        message.activePhase != AgentPhase.STREAMING_FINAL &&
        message.activePhase != AgentPhase.COMPLETED &&
        message.activePhase != AgentPhase.FAILED &&
        message.activePhase != AgentPhase.CANCELLED
    val tailGrouped = showTail && items.lastOrNull() is AssistantTimelineItem.Activity

    if (items.isEmpty() && !showTail) return

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items.forEachIndexed { index, item ->
            when (item) {
                is AssistantTimelineItem.Text -> ChatMarkdownContent(
                    text = item.text,
                    isStreaming = message.isStreaming,
                )
                is AssistantTimelineItem.Activity -> {
                    val groupOwnsTail = tailGrouped && index == items.lastIndex
                    val running = message.isStreaming &&
                        (groupOwnsTail || item.steps.any { it.status == AgentStepStatus.RUNNING })
                    AgentBackgroundStatusBar(
                        steps = item.steps,
                        activePhase = message.activePhase,
                        activePhaseLabel = if (groupOwnsTail) message.activePhaseLabel else
                            item.steps.lastOrNull { it.status == AgentStepStatus.RUNNING }?.let { com.example.fcc.ui.components.activityTitle(it) }.orEmpty(),
                        isStreaming = running,
                        onClick = onOpenSummary,
                    )
                }
            }
        }
        if (showTail && !tailGrouped) {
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
