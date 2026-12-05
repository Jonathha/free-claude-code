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
        assertEquals("a\r\nc\r\nd\r\n", exactEditWithLineEndings("a\r\nb\r\n", "b\n", "c\nd\n", false))
    }
}
