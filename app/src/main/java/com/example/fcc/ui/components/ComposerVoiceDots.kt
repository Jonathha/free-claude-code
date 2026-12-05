package com.example.fcc.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors
import kotlin.math.abs
import kotlin.math.sin

@Composable
internal fun ComposerVoiceDots(voiceLevel: Float, modifier: Modifier = Modifier) {
    val colors = LocalFccColors.current
    val level by animateFloatAsState(
        targetValue = voiceLevel.coerceIn(0f, 1f),
        animationSpec = tween(85),
        label = "composer_voice_level",
    )
    Canvas(modifier = modifier.height(30.dp).testTag("composer_voice_waveform")) {
        val count = 25
        val step = size.width / count
        val middle = size.height / 2f
        val small = 3.dp.toPx()
        for (index in 0 until count) {
            val distance = abs(index - (count - 1) / 2f) / (count / 2f)
            val envelope = (1f - distance * 0.65f)
            val rhythm = abs(sin(index * 0.72f))
            val height = small + 16.dp.toPx() * level * envelope * (0.25f + rhythm * 0.75f)
            val x = step * (index + 0.5f)
            drawLine(colors.textStrong.copy(alpha = 0.94f),
                Offset(x, middle - height / 2f),
                Offset(x, middle + height / 2f),
                strokeWidth = 2.6.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}
