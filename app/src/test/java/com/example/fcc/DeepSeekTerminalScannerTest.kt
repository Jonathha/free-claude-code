package com.example.fcc

import com.example.fcc.auth.DeepSeekTerminalScanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepSeekTerminalScannerTest {
    private val frame = "<fcc-terminal:abc123>{\"command\":\"pwd\"}</fcc-terminal>"

    @Test fun recognizesEveryFragmentBoundary() {
        val input = "Texto antes\\n".replace("\\n", "\n") + frame + "\nTexto depois"
        for (size in 1..input.length + 1) {
            val scanner = DeepSeekTerminalScanner(8_192)
            val output = StringBuilder()
            input.chunked(size).forEach { output.append(scanner.accept(it)) }
            output.append(scanner.finish())
            assertEquals(frame, scanner.completedFrame)
            assertEquals("Texto antes\n\nTexto depois", output.toString())
            assertFalse(scanner.invalidFrame)
        }
    }

    @Test fun rejectsPartialDuplicateAndOversizedFrames() {
        val truncated = DeepSeekTerminalScanner(8_192)
        truncated.accept(frame.dropLast(8))
        truncated.finish()
        assertTrue(truncated.invalidFrame)

        val duplicate = DeepSeekTerminalScanner(8_192)
        duplicate.accept("$frame\n$frame")
        duplicate.finish()
        assertTrue(duplicate.invalidFrame)

        val oversized = DeepSeekTerminalScanner(8_192)
        assertEquals("", oversized.accept("<fcc-terminal:abc123>" + "A".repeat(9_000) + "</fcc-terminal>"))
        oversized.finish()
        assertTrue(oversized.invalidFrame)
    }

    @Test fun leavesCodeAndQuotedExamplesAsText() {
        val examples = listOf("Exemplo $frame", "> $frame", "```\n$frame\n```")
        for (example in examples) {
            val scanner = DeepSeekTerminalScanner(8_192)
            assertEquals(example, scanner.accept(example) + scanner.finish())
            assertEquals(null, scanner.completedFrame)
            assertFalse(scanner.invalidFrame)
        }
    }
}
