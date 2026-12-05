package com.example.fcc.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ComposerVoiceStartButton(enabled: Boolean, onClick: () -> Unit) {
    val colors = LocalFccColors.current
    val fill = if (colors.isDark) Color.White else colors.textStrong
    val ink = if (colors.isDark) Color(0xFF19191C) else Color.White
    Box(
        modifier = Modifier.minimumInteractiveComponentSize().size(42.dp)
            .clip(CircleShape).background(fill)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = "Iniciar ditado por voz" }
            .testTag("composer_voice_start"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            val heights = floatArrayOf(5f, 11f, 15f, 7f, 20f, 7f, 15f, 11f, 5f)
            val step = size.width / 9f
            val mid = size.height / 2f
            heights.forEachIndexed { index, height ->
                val x = step * (index + 0.5f)
                val half = height.dp.toPx() / 2f
                drawLine(ink, Offset(x, mid - half), Offset(x, mid + half),
                    strokeWidth = 1.55.dp.toPx(), cap = StrokeCap.Round)
            }
        }
    }
}
