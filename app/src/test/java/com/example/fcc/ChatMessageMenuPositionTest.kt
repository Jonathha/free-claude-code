package com.example.fcc

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.example.fcc.ui.screens.ChatMessageMenuPosition
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatMessageMenuPositionTest {
    private val viewport = IntSize(360, 640)
    private val menu = IntSize(210, 108)

    @Test fun usesSpaceBelowWhenAvailable() {
        assertEquals(IntOffset(130, 180), ChatMessageMenuPosition.calculatePosition(
            IntRect(120, 80, 340, 180), viewport, LayoutDirection.Ltr, menu))
    }

    @Test fun movesAboveWhenNearBottom() {
        assertEquals(IntOffset(130, 412), ChatMessageMenuPosition.calculatePosition(
            IntRect(120, 520, 340, 620), viewport, LayoutDirection.Ltr, menu))
    }

    @Test fun clampsMenuToWindowWhenAnchorIsClipped() {
        assertEquals(IntOffset(0, 0), ChatMessageMenuPosition.calculatePosition(
            IntRect(-40, -200, 100, -20), viewport, LayoutDirection.Ltr, menu))
    }
    @Test fun clampsOversizedMenuToWindow() {
        assertEquals(IntOffset(0, 0), ChatMessageMenuPosition.calculatePosition(
            IntRect(40, 30, 100, 80), IntSize(100, 90), LayoutDirection.Ltr, menu))
    }
}
