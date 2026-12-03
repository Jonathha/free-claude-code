package com.example.fcc.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.AgentStepRecord

@Composable
internal fun AgentSummaryTimelineRow(step: AgentStepRecord, showBottomLine: Boolean, highlightLine: Boolean) {
    var expanded by remember(step.id) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).clickable(enabled = step.detail.isNotBlank()) { expanded = !expanded }) {
        AgentSummaryTimelineRail(step, showBottomLine, highlightLine)
        Spacer(Modifier.width(12.dp))
        AgentSummaryStepContent(step, expanded, Modifier.weight(1f))
    }
}
