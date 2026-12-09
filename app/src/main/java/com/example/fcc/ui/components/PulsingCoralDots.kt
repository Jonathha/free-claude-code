package com.example.fcc.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors
import kotlin.math.abs

@Composable
fun PulsingCoralDots(modifier: Modifier = Modifier) {
    val colors = LocalFccColors.current
    val transition = rememberInfiniteTransition(label = "agent_coral_dots")
    val phase = transition.animateFloat(
        initialValue = 0f, targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "dots_wave",
    )
    Canvas(modifier.size(width = 19.5.dp, height = 4.5.dp)) {
        val radius = 2.25.dp.toPx()
        val step = 7.5.dp.toPx()
        for (idx in 0 until 3) {
            val distance = abs(phase.value - idx).coerceAtMost(1.5f)
            val alpha = (1f - (distance / 1.5f) * 0.72f).coerceIn(0.26f, 1f)
            drawCircle(colors.orange.copy(alpha = alpha), radius, Offset(radius + step * idx, size.height / 2))
        }
    }
}
