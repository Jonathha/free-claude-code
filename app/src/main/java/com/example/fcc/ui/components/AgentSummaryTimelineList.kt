package com.example.fcc.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.AgentPhase
import com.example.fcc.agent.AgentStepRecord
import com.example.fcc.agent.AgentStepStatus

@Composable
internal fun AgentSummaryTimelineList(
    steps: List<AgentStepRecord>, isStreaming: Boolean, activePhase: AgentPhase, activePhaseLabel: String,
    onOpen: (AgentStepRecord) -> Unit,
) {
    LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        itemsIndexed(steps, key = { _, item -> item.id }) { idx, step ->
            val isLastItem = idx == steps.lastIndex && !isStreaming
            AgentSummaryTimelineRow(step, !isLastItem, isStreaming && idx == steps.lastIndex, onOpen)
        }
        if (isStreaming && steps.none { it.status == AgentStepStatus.RUNNING } &&
            activePhase != AgentPhase.STREAMING_FINAL && activePhase != AgentPhase.COMPLETED &&
            activePhase != AgentPhase.FAILED && activePhase != AgentPhase.CANCELLED
        ) item(key = "active_tail") { AgentSummaryActiveTail(activePhase, activePhaseLabel) }
    }
}
