package com.example.fcc.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

internal fun DrawScope.drawGeneratingBreath(phase: Float, coreColor: Color, ringColor: Color) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val maxR = size.minDimension / 2f
    val coreRadius = maxR * (0.34f + 0.16f * phase)
    val haloRadius = maxR * (0.62f + 0.28f * phase)
    drawCircle(
        color = ringColor.copy(alpha = 0.34f - 0.18f * phase),
        radius = haloRadius,
        center = center,
        style = Stroke(width = 1.4.dp.toPx()),
    )
    drawCircle(
        color = coreColor.copy(alpha = 0.72f + 0.25f * phase),
        radius = coreRadius,
        center = center,
    )
}
