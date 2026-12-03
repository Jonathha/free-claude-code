package com.example.fcc.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.AgentPhase
import com.example.fcc.agent.AgentStepRecord
import com.example.ui.theme.LocalFccColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentSummaryBottomSheet(
    steps: List<AgentStepRecord>, activePhase: AgentPhase, activePhaseLabel: String,
    isStreaming: Boolean, onDismiss: () -> Unit,
) {
    val colors = LocalFccColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.panel, contentColor = colors.textStrong,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(Modifier.padding(top = 10.dp, bottom = 4.dp).size(width = 36.dp, height = 4.dp)
                .clip(CircleShape).background(colors.lineStrong))
        },
        modifier = Modifier.testTag("agent_summary_sheet"),
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            AgentSummarySheetHeader(onDismiss)
            AgentSummaryTimelineList(steps, isStreaming, activePhase, activePhaseLabel)
        }
    }
}
