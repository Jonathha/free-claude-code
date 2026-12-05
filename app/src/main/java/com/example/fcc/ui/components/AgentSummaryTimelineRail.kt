package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.*
import com.example.ui.theme.LocalFccColors

@Composable
internal fun AgentSummaryTimelineRail(step: AgentStepRecord, showBottomLine: Boolean, highlightLine: Boolean) {
    val colors = LocalFccColors.current
    Column(Modifier.width(28.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (step.iconKind == AgentStepIconKind.THINKING) {
            if (step.status == AgentStepStatus.DONE) {
                Icon(Icons.Default.History, "Análise concluída", tint = colors.muted,
                    modifier = Modifier.padding(vertical = 4.dp).size(20.dp))
            } else {
                Box(Modifier.padding(vertical = 8.dp).size(8.dp).clip(CircleShape).background(stepStatusColor(step.status, true)))
            }
        } else {
            Surface(
                shape = RoundedCornerShape(7.dp), color = colors.panelStrong,
                border = BorderStroke(1.dp, if (step.status == AgentStepStatus.ERROR) colors.error.copy(alpha = 0.5f) else colors.lineStrong),
                modifier = Modifier.size(28.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(stepIcon(step), null, tint = stepStatusColor(step.status, false), modifier = Modifier.size(15.dp))
                }
            }
        }
        if (showBottomLine) {
            Box(Modifier.width(1.5.dp).weight(1f, fill = true).padding(vertical = 2.dp)
                .background(if (highlightLine) colors.orange.copy(alpha = 0.7f) else colors.lineStrong))
        }
    }
}

@Composable
private fun stepStatusColor(status: AgentStepStatus, thinking: Boolean): androidx.compose.ui.graphics.Color {
    val colors = LocalFccColors.current
    return when (status) {
        AgentStepStatus.RUNNING -> colors.orange
        AgentStepStatus.ERROR -> colors.error
        AgentStepStatus.DONE -> if (thinking) colors.muted.copy(alpha = 0.65f) else colors.textStrong
    }
}

private fun stepIcon(step: AgentStepRecord): ImageVector = when (step.iconKind) {
    AgentStepIconKind.THINKING -> Icons.Default.Psychology
    AgentStepIconKind.TERMINAL -> Icons.Default.Terminal
    AgentStepIconKind.FILE -> when (step.toolName) {
        "read_file" -> Icons.Default.MenuBook
        "edit_file", "write_file" -> Icons.Default.Edit
        else -> Icons.Default.FolderOpen
    }
    AgentStepIconKind.SEARCH -> Icons.Default.Search
    AgentStepIconKind.DEVICE -> Icons.Default.PhoneAndroid
    AgentStepIconKind.PREVIEW -> Icons.Default.Description
    AgentStepIconKind.SHIELD -> Icons.Default.Shield
}
