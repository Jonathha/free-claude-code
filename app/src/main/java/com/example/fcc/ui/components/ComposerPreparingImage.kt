package com.example.fcc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ComposerPreparingImage() {
    val colors = LocalFccColors.current
    Box(
        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).background(colors.panelStrong),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            strokeWidth = 2.dp,
            color = colors.accent,
        )
    }
    Text(
        text = "Preparando imagem...",
        style = MaterialTheme.typography.bodySmall,
        color = colors.muted,
    )
}
