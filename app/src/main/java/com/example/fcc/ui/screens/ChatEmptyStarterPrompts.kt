package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun ChatEmptyStarterPrompts(onStarterPromptClick: (String) -> Unit) {
    val colors = LocalFccColors.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        STARTER_PROMPTS.forEach { suggestion ->
            Surface(
                onClick = { onStarterPromptClick(suggestion) },
                shape = RoundedCornerShape(14.dp),
                color = colors.panel,
                border = BorderStroke(1.dp, colors.lineStrong),
            ) {
                Text(
                    text = suggestion,
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = colors.textStrong,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
        }
    }
}
