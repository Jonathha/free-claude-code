package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.AgentFileDiff
import com.example.ui.theme.LocalFccColors

@Composable
internal fun AgentDiffPreview(diff: AgentFileDiff) {
    val colors = LocalFccColors.current
    Surface(shape = RoundedCornerShape(10.dp), color = colors.panelStrong, border = BorderStroke(1.dp, colors.lineStrong)) {
        Box(Modifier.fillMaxWidth()) {
            Column {
                diff.lines.forEach { AgentDiffRow(it) }
            }
            if (diff.truncated) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(28.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, colors.panelStrong))))
        }
    }
}
