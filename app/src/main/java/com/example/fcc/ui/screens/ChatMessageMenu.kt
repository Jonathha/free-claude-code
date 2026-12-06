package com.example.fcc.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.example.ui.theme.LocalFccColors
import kotlinx.coroutines.launch

internal object ChatMessageMenuPosition : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = (anchorBounds.right - popupContentSize.width)
            .coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val maxY = (windowSize.height - popupContentSize.height).coerceAtLeast(0)
        val below = anchorBounds.bottom
        val above = anchorBounds.top - popupContentSize.height
        val y = when {
            below in 0..maxY -> below
            above in 0..maxY -> above
            else -> below.coerceIn(0, maxY)
        }
        return IntOffset(x, y)
    }
}

@Composable
internal fun ChatMessageMenu(
    hasText: Boolean,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onSelect: () -> Unit,
    onEdit: (() -> Unit)?,
) {
    val colors = LocalFccColors.current
    if (!hasText && onEdit == null) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    val opacity = remember { Animatable(0f) }
    LaunchedEffect(Unit) { opacity.animateTo(1f, tween(160)) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    fun close(action: (() -> Unit)? = null) {
        if (closing) return
        closing = true
        scope.launch {
            opacity.animateTo(0f, tween(120))
            onDismiss()
            action?.invoke()
        }
    }
    Popup(
        popupPositionProvider = ChatMessageMenuPosition,
        onDismissRequest = { close() },
        properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true),
    ) {
        val shape = RoundedCornerShape(23.dp)
        Column(
            Modifier.width(210.dp).graphicsLayer {
                alpha = opacity.value
                scaleX = 0.96f + 0.04f * opacity.value
                scaleY = scaleX
            }.clip(shape).background(colors.panelStrong)
                .border(1.dp, colors.lineStrong, shape).padding(6.dp),
        ) {
            if (hasText) {
                ChatMessageMenuRow("Copiar mensagem", COPY_PATH, colors.textStrong) { close(onCopy) }
                ChatMessageMenuRow("Selecionar texto", SELECT_PATH, colors.textStrong) { close(onSelect) }
            }
            if (onEdit != null) {
                ChatMessageMenuRow("Editar", EDIT_PATH, colors.textStrong) { close(onEdit) }
            }
        }
    }
}

private const val COPY_PATH = "M10 8h8a2 2 0 0 1 2 2v9a2 2 0 0 1 -2 2h-8a2 2 0 0 1 -2 -2v-9a2 2 0 0 1 2 -2z M16 8V5a2 2 0 0 0 -2 -2H5a2 2 0 0 0 -2 2v9a2 2 0 0 0 2 2h3"
private const val SELECT_PATH = "M7 4h12v15H7 M4 2h5 M6.5 2v20 M4 22h5 M11 8h5m-5 5h5"
private const val EDIT_PATH = "m14 5 5 5 M4 20l5 -1L21 7a2 2 0 0 0 0 -3l-1 -1a2 2 0 0 0 -3 0L5 15z"

@Composable
private fun ChatMessageMenuRow(label: String, icon: String, tint: Color, onClick: () -> Unit) {
    val path = remember(icon) { PathParser().parsePathString(icon).toPath() }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val highlight = animateFloatAsState(
        targetValue = if (pressed) 0.10f else 0f,
        animationSpec = tween(if (pressed) 90 else 120),
        label = "chat_message_menu_press",
    )
    Row(
        Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(24.dp))
            .drawBehind {
                val alpha = highlight.value
                if (alpha > 0f) drawRect(tint.copy(alpha = alpha))
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(21.dp)) {
            scale(size.width / 24f, size.height / 24f, pivot = Offset.Zero) {
                drawPath(path, tint, style = Stroke(width = 1.65f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        Text(label, color = tint, fontSize = 15.sp, maxLines = 1)
    }
}
