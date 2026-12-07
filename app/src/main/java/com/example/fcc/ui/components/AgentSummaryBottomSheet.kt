package com.example.fcc.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.AgentPhase
import com.example.fcc.agent.AgentStepRecord
import com.example.fcc.agent.AgentStepStatus
import com.example.ui.theme.LocalFccColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentSummaryBottomSheet(
    steps: List<AgentStepRecord>, activePhase: AgentPhase, activePhaseLabel: String,
    isStreaming: Boolean, onDismiss: () -> Unit,
) {
    val colors = LocalFccColors.current
    val screenHeight = LocalConfiguration.current.screenHeightDp
    val maxHeight = (screenHeight * 0.90f).dp
    val minHeight = (screenHeight * 0.44f).dp
    var selectedId by remember { mutableStateOf<String?>(null) }
    val timelineState = rememberLazyListState()
    val scrollBoundary = remember { AgentSummaryScrollBoundary() }
    val selected = steps.firstOrNull { it.id == selectedId && hasActivityDetails(it) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.panel, contentColor = colors.textStrong,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        dragHandle = {
            Box(Modifier.padding(top = 10.dp, bottom = 4.dp).size(width = 36.dp, height = 4.dp)
                .clip(CircleShape).background(colors.lineStrong))
        },
        modifier = Modifier.testTag("agent_summary_sheet"),
    ) {
        Column(Modifier.fillMaxWidth().heightIn(min = minHeight, max = maxHeight).padding(bottom = 16.dp)) {
            AgentSummarySheetHeader(
                title = selected?.let { if (it.status == AgentStepStatus.ERROR && !activityTitle(it).startsWith("Falhou:")) "Falhou: ${activityTitle(it)}" else activityTitle(it) } ?: "Resumo",
                onDismiss = onDismiss,
                onBack = if (selectedId != null) ({ selectedId = null }) else null,
            )
            AnimatedContent(targetState = selectedId, modifier = Modifier.nestedScroll(scrollBoundary),
                label = "agent_activity_navigation") { id ->
                val step = steps.firstOrNull { it.id == id && hasActivityDetails(it) }
                if (step == null) AgentSummaryTimelineList(steps, isStreaming, activePhase, activePhaseLabel, timelineState) { selectedId = it.id }
                else AgentSummaryDetail(step)
            }
        }
    }
}
