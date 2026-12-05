package com.example.fcc.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.example.ui.theme.LocalFccColors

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
    val canEdit = onEdit != null
    val rows = (if (hasText) 2 else 0) + (if (canEdit) 1 else 0)
    if (rows == 0) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    val html = remember(colors, hasText, canEdit) {
        chatMenuHtml(colors.panelStrong, colors.textStrong, colors.card, colors.lineStrong, hasText, canEdit)
    }
    val opacity = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    fun close(action: (() -> Unit)? = null) {
        if (closing) return
        closing = true
        scope.launch {
            opacity.animateTo(0f, tween(120))
            action?.invoke()
            onDismiss()
        }
    }
    Popup(
        popupPositionProvider = ChatMessageMenuPosition,
        onDismissRequest = { close() },
        properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true),
    ) {
        Box(Modifier.graphicsLayer {
            alpha = opacity.value
            scaleX = 0.96f + 0.04f * opacity.value
            scaleY = 0.96f + 0.04f * opacity.value
        }) {
            ChatMessageLocalWebView(html, Modifier.width(210.dp).height((12 + 48 * rows).dp)) { action ->
                when (action) {
                    "copy" -> if (hasText) close(onCopy) else Unit
                    "select" -> if (hasText) close(onSelect) else Unit
                    "edit" -> if (onEdit != null) close(onEdit) else Unit
                }
            }
        }
    }
}
