package com.example.fcc

import com.example.fcc.agent.exactEditWithLineEndings
import com.example.fcc.agent.replaceExactFileText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExactFileEditTest {
    @Test fun preservesUnchangedText() {
        assertEquals("a\nchanged\nz\n", replaceExactFileText("a\nold\nz\n", "old", "changed", false))
    }

    @Test fun rejectsMissingOrAmbiguousMatch() {
        assertTrue(runCatching { replaceExactFileText("x", "y", "z", false) }.isFailure)
        assertTrue(runCatching { replaceExactFileText("xx", "x", "z", false) }.isFailure)
        assertTrue(runCatching { replaceExactFileText("x", "", "z", false) }.isFailure)
    }

    @Test fun explicitReplaceAllAndCrLf() {
        assertEquals("zz", replaceExactFileText("xx", "x", "z", true))
        assertEquals("a\r\nc\r\nd\r\n", exactEditWithLineEndings("a\r\nb\r\n", "b\n", "c\nd\n", false, listOf(2..2)))
    }

    @Test fun editsOnlyTheReadLines() {
        val text = "alfa\ncorreção\ninalterado"
        assertEquals("alfa\ncerto\ninalterado",
            exactEditWithLineEndings(text, "correção", "certo", false, listOf(2..2)))
        assertTrue(runCatching {
            exactEditWithLineEndings(text, "inalterado", "novo", false, listOf(2..2))
        }.exceptionOrNull()?.message.orEmpty().contains("3..3"))
    }

    @Test fun rejectsCrossingUnreadLinesAndJoiningAnUnreadNeighbor() {
        val text = "a\r\nb\r\nc"
        assertTrue(runCatching {
            exactEditWithLineEndings(text, "a\nb\nc", "novo", false, listOf(1..1, 3..3))
        }.exceptionOrNull()?.message.orEmpty().contains("1..3"))
        assertTrue(runCatching {
            exactEditWithLineEndings(text, "b\n", "novo", false, listOf(2..2))
        }.exceptionOrNull()?.message.orEmpty().contains("2..3"))
        assertEquals("a\r\nnovoc", exactEditWithLineEndings(text, "b\n", "novo", false, listOf(2..3)))
    }

    @Test fun replaceAllRequiresEveryOccurrenceToBeRead() {
        val text = "x\ny\nx"
        assertTrue(runCatching {
            exactEditWithLineEndings(text, "x", "z", true, listOf(1..1))
        }.exceptionOrNull()?.message.orEmpty().contains("3..3"))
        assertEquals("z\ny\nz", exactEditWithLineEndings(text, "x", "z", true, listOf(1..1, 3..3)))
    }
    @Test fun adjacentLineAndCharacterReadsAllowAnExactEditButDoNotCoverAGap() {
        val text = "prefix\r\n" + "anchor" + "a".repeat(16000)
        assertEquals(text.replace("anchor", "better"),
            exactEditWithLineEndings(text, "prefix\nanchor", "prefix\nbetter", false, listOf(1..1), listOf(8..13)))
        assertTrue(runCatching {
            exactEditWithLineEndings(text, "prefix\nanchor", "prefix\nbetter", false, listOf(1..1), listOf(9..13))
        }.isFailure)
    }
}
