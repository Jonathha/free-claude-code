package com.example.fcc.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fcc.agent.*
import com.example.ui.theme.LocalFccColors

@Composable
internal fun AgentSummaryStepContent(step: AgentStepRecord, modifier: Modifier) {
    val colors = LocalFccColors.current
    Column(modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(activityTitle(step), style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 15.sp, fontWeight = if (step.iconKind == AgentStepIconKind.THINKING) FontWeight.Normal else FontWeight.SemiBold),
                color = if (step.iconKind == AgentStepIconKind.THINKING) colors.muted else colors.textStrong,
                maxLines = if (step.iconKind == AgentStepIconKind.THINKING) 1 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (step.status == AgentStepStatus.ERROR) Icon(Icons.Default.Warning, "Falhou", tint = colors.error, modifier = Modifier.size(15.dp))
            if (hasActivityDetails(step)) Icon(Icons.Default.ChevronRight, null, tint = colors.muted, modifier = Modifier.size(16.dp))
        }
        step.diffPreview?.let { AgentDiffPreview(it) }
        if (step.iconKind == AgentStepIconKind.PREVIEW && step.detail.isNotBlank())
            Text(step.detail, style = MaterialTheme.typography.bodySmall, color = colors.muted)
    }
}
