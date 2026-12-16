package com.example.fcc.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.AgentStepRecord

@Composable
internal fun AgentSummaryTimelineRow(step: AgentStepRecord, showBottomLine: Boolean, highlightLine: Boolean, onOpen: (AgentStepRecord) -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)
        .then(if (hasActivityDetails(step)) Modifier.clickable { onOpen(step) } else Modifier)) {
        AgentSummaryTimelineRail(step, showBottomLine, highlightLine)
        Spacer(Modifier.width(12.dp))
        AgentSummaryStepContent(step, Modifier.weight(1f), running = highlightLine)
    }
}

internal fun hasActivityDetails(step: AgentStepRecord) =
    !isSummaryNote(step) &&
        (step.detail.isNotBlank() || step.requestDetail.isNotBlank() || step.resultDetail.isNotBlank() ||
            step.activityPath.isNotBlank() || step.diffPreview != null)
