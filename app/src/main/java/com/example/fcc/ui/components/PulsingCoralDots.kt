package com.example.fcc.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors
import kotlin.math.abs

@Composable
fun PulsingCoralDots(modifier: Modifier = Modifier) {
    val colors = LocalFccColors.current
    val transition = rememberInfiniteTransition(label = "agent_coral_dots")
    val phase by transition.animateFloat(
        initialValue = 0f, targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "dots_wave",
    )
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        for (idx in 0 until 3) {
            val distance = abs(phase - idx).coerceAtMost(1.5f)
            val alpha = (1f - (distance / 1.5f) * 0.72f).coerceIn(0.26f, 1f)
            Box(Modifier.size(4.5.dp).clip(CircleShape).background(colors.orange.copy(alpha = alpha)))
        }
    }
}
