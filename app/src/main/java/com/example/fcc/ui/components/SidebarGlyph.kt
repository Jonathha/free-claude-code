package com.example.fcc.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

@Composable
internal fun SidebarGlyph(progress: Float, strokeColor: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val strokePx = 1.9.dp.toPx()
        val topY = size.height * 0.34f
        val bottomY = size.height * 0.66f
        val startX = size.width * 0.12f
        val topEndX = size.width * (0.88f - 0.14f * progress)
        val bottomEndX = size.width * (0.58f + 0.24f * progress)
        drawLine(
            color = strokeColor,
            start = Offset(startX, topY),
            end = Offset(topEndX, topY),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = strokeColor,
            start = Offset(startX + size.width * 0.06f * progress, bottomY),
            end = Offset(bottomEndX, bottomY),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )
    }
}
