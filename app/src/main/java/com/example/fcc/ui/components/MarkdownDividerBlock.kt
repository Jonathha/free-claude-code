package com.example.fcc.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.theme.FccSemanticColors

@Composable
internal fun MarkdownDividerBlock(colors: FccSemanticColors) {
    HorizontalDivider(
        color = colors.line,
        modifier = Modifier.padding(vertical = 4.dp),
    )
}
