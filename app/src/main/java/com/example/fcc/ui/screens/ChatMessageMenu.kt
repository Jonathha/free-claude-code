package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.height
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
            below <= maxY -> below
            above >= 0 -> above
            else -> below.coerceIn(0, maxY)
        }
        return IntOffset(x, y)
    }
}

@Composable
internal fun ChatMessageMenu(onDismiss: () -> Unit, onCopy: () -> Unit, onSelect: () -> Unit) {
    val colors = LocalFccColors.current
    val html = remember(colors) { chatMenuHtml(colors.panelStrong, colors.textStrong, colors.card, colors.lineStrong) }
    Popup(
        popupPositionProvider = ChatMessageMenuPosition,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true),
    ) {
        ChatMessageLocalWebView(html, Modifier.width(210.dp).height(108.dp)) { action ->
            when (action) {
                "copy" -> { onDismiss(); onCopy() }
                "select" -> { onDismiss(); onSelect() }
            }
        }
    }
}
