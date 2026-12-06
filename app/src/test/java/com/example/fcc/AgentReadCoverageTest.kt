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

    @Test fun editUsesOnlyLinesActuallyReturnedByReadFile() {
        val file = File.createTempFile("fcc-read", ".txt")
        try {
            val before = "primeira\nsegunda\nterceira"
            file.writeText(before)
            val bytes = file.readBytes()
            val versions = FileReadVersions()
            val read = readAgentFilePage(file, 1, 3, maxBytes = 100, limit = 14)
            assertEquals(1, read.page.lastFullLine)
            versions.recordReadDigest(file, read.hash, 1, read.page.lastFullLine, read.page.totalLines)
            val ranges = versions.readRangesForEdit(file, bytes)
            assertEquals(listOf(1..1), ranges)
            assertTrue(runCatching {
                exactEditWithLineEndings(before, "segunda", "nova", false, ranges)
            }.isFailure)
            val after = exactEditWithLineEndings(before, "primeira", "nova", false, ranges).toByteArray()
            versions.record(file, after, false)
            assertTrue(versions.readRangesForEdit(file, after).isEmpty())
            assertTrue(runCatching { versions.readRangesForEdit(file, bytes) }.isFailure)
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
