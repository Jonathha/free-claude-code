package com.example.fcc.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
fun ExclusiveGeneratingIndicator(modifier: Modifier = Modifier) {
    val colors = LocalFccColors.current
    val transition = rememberInfiniteTransition(label = "ai_generating_breath")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breath_phase",
    )
    Canvas(
        modifier = modifier
            .size(18.dp)
            .semantics { contentDescription = "Gerando resposta" }
            .testTag("ai_generating_indicator"),
    ) {
        drawGeneratingBreath(phase, colors.textStrong, colors.accent)
    }
}
