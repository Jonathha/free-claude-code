package com.example.fcc.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer

@Composable
internal fun Modifier.agentActivityShimmer(base: Color, highlight: Color): Modifier {
    val transition = rememberInfiniteTransition(label = "activity_title")
    val phase = transition.animateFloat(
        initialValue = -0.4f, targetValue = 1.4f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing)),
        label = "activity_title_shimmer",
    )
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            if (size.width > 0f) {
                val center = phase.value * size.width
                val span = size.width * 0.35f
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(base, highlight, base),
                        startX = center - span, endX = center + span,
                    ),
                    blendMode = BlendMode.SrcIn,
                )
            }
        }
}
