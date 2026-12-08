package com.example.fcc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fcc.agent.*
import com.example.ui.theme.LocalFccColors
import com.example.ui.theme.MonoTextStyle

internal const val AGENT_DIFF_LINE_PREVIEW_LIMIT = 2_048

@Composable
internal fun AgentDiffRow(line: AgentDiffLine) {
    val colors = LocalFccColors.current
    val dark = colors.panel.luminance() < 0.5f
    val added = if (dark) Color(0xFF63D58D) else Color(0xFF18783F)
    val removed = colors.error
    val tint = when (line.kind) {
        AgentDiffKind.ADD -> added.copy(alpha = 0.10f)
        AgentDiffKind.REMOVE -> removed.copy(alpha = 0.10f)
        else -> Color.Transparent
    }
    val marker = when (line.kind) {
        AgentDiffKind.ADD -> "+"
        AgentDiffKind.REMOVE -> "-"
        AgentDiffKind.GAP -> "…"
        else -> " "
    }
    val markerColor = when (line.kind) {
        AgentDiffKind.ADD -> added
        AgentDiffKind.REMOVE -> removed
        else -> colors.muted
    }
    val highlighted = remember(line.text, dark) {
        val text = line.text
        val cap = AGENT_DIFF_LINE_PREVIEW_LIMIT
        val preview = if (text.length > cap) {
            val end = if (text[cap].isLowSurrogate()) cap - 1 else cap
            text.substring(0, end) + " … [linha parcial]"
        } else text
        highlightDiffCode(preview, dark)
    }
    Row(Modifier.fillMaxWidth().background(tint).padding(vertical = 2.dp, horizontal = 7.dp)) {
        Text(marker + (line.newLine ?: line.oldLine ?: ""), style = MonoTextStyle.copy(fontSize = 11.sp),
            color = markerColor, modifier = Modifier.width(44.dp))
        Text(highlighted, style = MonoTextStyle.copy(fontSize = 12.sp, lineHeight = 17.sp),
            color = colors.textStrong, modifier = Modifier.weight(1f))
    }
}
