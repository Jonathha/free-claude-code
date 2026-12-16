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
internal fun AgentSummaryStepContent(step: AgentStepRecord, modifier: Modifier, running: Boolean = false) {
    val colors = LocalFccColors.current
    Column(modifier.heightIn(min = 44.dp).padding(top = 2.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(activityTitle(step), style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 16.sp, lineHeight = 24.sp, fontWeight = if (isSummaryNote(step)) FontWeight.Normal else FontWeight.SemiBold),
                color = colors.textStrong,
                maxLines = if (isSummaryNote(step)) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).then(
                    if (running) Modifier.agentActivityShimmer(colors.muted, colors.textStrong) else Modifier,
                ))
            if (step.status == AgentStepStatus.ERROR && !isSummaryNote(step)) Icon(Icons.Default.Warning, "Falhou", tint = colors.error, modifier = Modifier.size(15.dp))
            if (hasActivityDetails(step)) Icon(Icons.Default.ChevronRight, null, tint = colors.muted, modifier = Modifier.size(16.dp))
        }
        if (!isSummaryNote(step)) step.diffPreview?.let { AgentDiffPreview(it) }
        if (step.iconKind == AgentStepIconKind.PREVIEW && step.detail.isNotBlank())
            Text(step.detail, style = MaterialTheme.typography.bodySmall, color = colors.muted)
    }
}
