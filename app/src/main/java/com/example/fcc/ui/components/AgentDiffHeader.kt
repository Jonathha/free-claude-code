package com.example.fcc.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.AgentFileDiff
import com.example.ui.theme.LocalFccColors
import com.example.ui.theme.MonoTextStyle

@Composable
internal fun AgentDiffHeader(diff: AgentFileDiff) {
    val colors = LocalFccColors.current
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(diff.path, style = MonoTextStyle, color = colors.textStrong, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text("+${diff.added}", color = Color(0xFF45B978), style = MonoTextStyle)
        Text("-${diff.removed}", color = colors.error, style = MonoTextStyle)
    }
}
