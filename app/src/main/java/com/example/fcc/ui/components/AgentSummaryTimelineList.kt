package com.example.fcc.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.material3.Text
import com.example.ui.theme.LocalFccColors
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.AgentPhase
import com.example.fcc.agent.AgentStepRecord
import com.example.fcc.agent.AgentStepStatus

@Composable
internal fun AgentSummaryTimelineList(
    steps: List<AgentStepRecord>, isStreaming: Boolean, activePhase: AgentPhase, activePhaseLabel: String,
    listState: LazyListState,
    onOpen: (AgentStepRecord) -> Unit,
) {
    val showTail = isStreaming && steps.none { it.status == AgentStepStatus.RUNNING } &&
        activePhase != AgentPhase.IDLE && activePhase != AgentPhase.STREAMING_FINAL &&
        activePhase != AgentPhase.COMPLETED && activePhase != AgentPhase.FAILED && activePhase != AgentPhase.CANCELLED
    LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 20.dp).testTag("agent_summary_timeline"), state = listState,
        contentPadding = PaddingValues(vertical = 8.dp)) {
        itemsIndexed(steps, key = { _, item -> item.id }) { idx, step ->
            val hasNext = idx < steps.lastIndex || showTail
            AgentSummaryTimelineRow(step, hasNext, isStreaming && step.status == AgentStepStatus.RUNNING, onOpen)
        }
        if (showTail) item(key = "active_tail") { AgentSummaryActiveTail(activePhase, activePhaseLabel) }
        if (steps.isEmpty() && !showTail) item(key = "empty_summary") {
            Text("Nenhum resumo disponibilizado.", color = LocalFccColors.current.muted,
                modifier = Modifier.padding(vertical = 12.dp))
        }
    }
}
