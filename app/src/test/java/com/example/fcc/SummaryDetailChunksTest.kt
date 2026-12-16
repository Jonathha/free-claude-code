package com.example.fcc

import com.example.fcc.ui.components.summaryDetailTextChunks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SummaryDetailChunksTest {
    @Test fun chunksPreserveAnOversizedLineAndSurrogatePairs() {
        val text = "x".repeat(4095) + "😀" + "y".repeat(12_000) + "\nÚltima linha"
        val chunks = summaryDetailTextChunks(text)
        assertEquals(text, chunks.joinToString(""))
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.length <= 4096 && !it.first().isLowSurrogate() && !it.last().isHighSurrogate() })
    }

    @Test fun shortDetailRemainsOneBlock() {
        assertEquals(listOf("resultado\ncurto"), summaryDetailTextChunks("resultado\ncurto"))
    }
}
