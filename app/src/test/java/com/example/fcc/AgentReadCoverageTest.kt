package com.example.fcc

import com.example.fcc.agent.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class AgentReadCoverageTest {
    @Test fun pagesMergeOnlyForTheSameContentVersion() {
        val file = File.createTempFile("fcc-read", ".txt")
        try {
            val versions = FileReadVersions()
            val bytes = "a\nb\nc\n".toByteArray()
            versions.recordRead(file, bytes, 1, 1, 3)
            assertTrue(runCatching { versions.requireCurrent(file, bytes, complete = true) }.isFailure)
            versions.recordRead(file, bytes, 2, 3, 3)
            versions.requireCurrent(file, bytes, complete = true)
            val changed = "a\nb\nd\n".toByteArray()
            versions.recordRead(file, changed, 3, 3, 3)
            assertTrue(runCatching { versions.requireCurrent(file, changed, complete = true) }.isFailure)
            assertTrue(runCatching { versions.requireCurrent(file, bytes) }.isFailure)
        } finally { file.delete() }
    }

    @Test fun outputBudgetDoesNotMarkUnreturnedLinesRead() {
        val page = readAgentTextPage("a  \nbb\nccc", 1, 3, limit = 11)
        assertEquals("1: a  \n", page.body)
        assertEquals(1, page.lastFullLine)
        assertEquals(3, page.totalLines)
        assertFalse(page.longLine)
        val oversized = readAgentTextPage("a".repeat(20), 1, 1, limit = 10)
        assertTrue(oversized.longLine)
        assertEquals(0, oversized.lastFullLine)
    }
}
