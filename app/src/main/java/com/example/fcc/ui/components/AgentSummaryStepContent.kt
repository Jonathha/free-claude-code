package com.example.fcc.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fcc.agent.*
import com.example.ui.theme.LocalFccColors

@Composable
internal fun AgentSummaryStepContent(step: AgentStepRecord, expanded: Boolean, modifier: Modifier) {
    val colors = LocalFccColors.current
    Column(modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                step.title, style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp, fontWeight = if (step.iconKind == AgentStepIconKind.THINKING) FontWeight.Normal else FontWeight.SemiBold,
                ), color = if (step.status == AgentStepStatus.ERROR) colors.error else colors.textStrong,
                modifier = Modifier.weight(1f),
            )
            if (step.detail.isNotBlank()) Icon(Icons.Default.ChevronRight, null, tint = colors.muted, modifier = Modifier.size(16.dp))
        }
        if (step.detail.isNotBlank()) {
            AnimatedVisibility(visible = expanded || step.iconKind == AgentStepIconKind.PREVIEW) {
                Text(step.detail, style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
        }
    }
}
