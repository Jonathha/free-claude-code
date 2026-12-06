package com.example.fcc.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fcc.agent.AgentPhase
import com.example.ui.theme.LocalFccColors

@Composable
internal fun AgentSummaryActiveTail(activePhase: AgentPhase, activePhaseLabel: String) {
    val colors = LocalFccColors.current
    Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(colors.orange))
        }
        Spacer(Modifier.width(12.dp))
        Text(activePhaseLabel.ifBlank { activePhase.defaultLabel.ifBlank { "Pensando" } },
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp), color = colors.muted,
            modifier = Modifier.agentActivityShimmer(colors.muted, colors.textStrong))
    }
}
