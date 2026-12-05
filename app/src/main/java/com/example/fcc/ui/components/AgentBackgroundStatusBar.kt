package com.example.fcc.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fcc.agent.*
import com.example.ui.theme.LocalFccColors

@Composable
fun AgentBackgroundStatusBar(
    steps: List<AgentStepRecord>, activePhase: AgentPhase, activePhaseLabel: String,
    isStreaming: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
) {
    val colors = LocalFccColors.current
    val running = isStreaming && activePhase != AgentPhase.COMPLETED &&
        activePhase != AgentPhase.FAILED && activePhase != AgentPhase.CANCELLED
    val displayLabel = rememberAgentActivityLabel(steps, activePhase, activePhaseLabel, running)
    Row(
        modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp).testTag("agent_status_bar"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (running) PulsingCoralDots()
        else if (steps.isNotEmpty() && steps.all { it.iconKind == AgentStepIconKind.THINKING && it.status == AgentStepStatus.DONE }) {
            Icon(Icons.Default.History, "Análise concluída", tint = colors.muted, modifier = Modifier.size(18.dp))
        }
        Text(
            displayLabel, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
            color = if (running) colors.textStrong.copy(alpha = 0.84f) else colors.muted,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
        )
        Icon(Icons.Default.ChevronRight, "Ver resumo da execução", tint = colors.muted.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
    }
}
