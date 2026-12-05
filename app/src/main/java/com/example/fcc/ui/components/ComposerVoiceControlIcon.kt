package com.example.fcc.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

/** Geometria exata dos três controles do campo de voz. */
@Composable
internal fun ComposerVoiceControlIcon(action: String, tint: Color) {
    Canvas(modifier = Modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val line = 2.dp.toPx()
        when (action) {
            "cancel" -> {
                drawLine(tint, Offset(w * 0.24f, h * 0.24f),
                    Offset(w * 0.76f, h * 0.76f), line, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.76f, h * 0.24f),
                    Offset(w * 0.24f, h * 0.76f), line, cap = StrokeCap.Round)
            }
            "send" -> {
                drawLine(tint, Offset(w * 0.5f, h * 0.81f),
                    Offset(w * 0.5f, h * 0.19f), line, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.5f, h * 0.19f),
                    Offset(w * 0.23f, h * 0.46f), line, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.5f, h * 0.19f),
                    Offset(w * 0.77f, h * 0.46f), line, cap = StrokeCap.Round)
            }
            else -> drawRoundRect(tint,
                topLeft = Offset(w * 0.26f, h * 0.26f),
                size = Size(w * 0.48f, h * 0.48f),
                cornerRadius = CornerRadius(w * 0.08f))
        }
    }
}
