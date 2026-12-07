package com.example.fcc

import com.example.fcc.ui.screens.chatWarmupIndices
import com.example.fcc.ui.components.cachedFinishedCodeChunks
import org.junit.Assert.*
import org.junit.Test

class ChatWarmupIndicesTest {
    @Test fun warmsOlderAndNewerMessagesAroundTheViewport() {
        assertEquals((49 downTo 42).toList() + (53..56).toList() + (50..52).toList(),
            chatWarmupIndices(100, 50, 52))
        assertEquals(listOf(0, 3, 4, 1, 2), chatWarmupIndices(5, 1, 2))
    }

    @Test fun handlesEmptyHistoryAndTailSpacerWithoutInvalidIndices() {
        assertTrue(chatWarmupIndices(0, 0, 0).isEmpty())
        assertEquals(listOf(0), chatWarmupIndices(1, 1, 1))
        val indices = chatWarmupIndices(10000, 9998, 10000)
        assertTrue(indices.all { it in 0 until 10000 })
        assertEquals(indices.size, indices.distinct().size)
        assertTrue(indices.size <= 20)
    }

    @Test fun cachedCodeChunksPreserveOriginalContentIncludingFinalNewline() {
        val code = (1..100).joinToString("\n") { "line $it" } + "\n"
        val chunks = cachedFinishedCodeChunks(code)
        assertEquals(code, chunks.joinToString("\n"))
        assertSame(chunks, cachedFinishedCodeChunks(code))
        assertEquals(listOf(""), cachedFinishedCodeChunks(""))
        assertEquals(listOf("single"), cachedFinishedCodeChunks("single"))
    }
}
