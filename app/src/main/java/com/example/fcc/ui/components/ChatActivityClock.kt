package com.example.fcc.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

private const val CLOCK_SVG = """
<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" aria-hidden="true">
  <path d="M13.5 3a9 9 0 1 1-9.2 6.3M12 6v6l3.5 2" fill="none" stroke="currentColor"
    stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"/>
  <path d="M3.55 7a1.15 1.15 0 1 0 2.3 0a1.15 1.15 0 1 0-2.3 0z
    M6.15 4.4a1.15 1.15 0 1 0 2.3 0a1.15 1.15 0 1 0-2.3 0z
    M9.45 3a1.15 1.15 0 1 0 2.3 0a1.15 1.15 0 1 0-2.3 0z" fill="currentColor"/>
</svg>
"""

private val clockSvgPaths by lazy {
    Regex("""<path d="([^"]+)"""").findAll(CLOCK_SVG).map { match ->
        PathParser().parsePathString(match.groupValues[1]).toPath()
    }.toList()
}

@Composable
internal fun ChatActivityClock(tint: Color) {
    Canvas(Modifier.size(18.dp)) {
        scale(size.width / 24f, size.height / 24f, pivot = Offset.Zero) {
            drawPath(clockSvgPaths[0], tint, style = Stroke(1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(clockSvgPaths[1], tint)
        }
    }
}
