package com.example.fcc

import com.example.fcc.agent.readAgentFilePage
import com.example.fcc.agent.readAgentTextPage
import com.example.fcc.terminal.BoundedProcessCapture
import java.io.File
import java.io.Reader
import java.io.StringReader
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Test

class AgentBoundedIoTest {
    @Test fun captureDrainsLongUnbrokenOutput() {
        val capture = BoundedProcessCapture(14_000)
        capture.drain(object : Reader() {
            var remaining = 32 * 1024 * 1024
            override fun read(buffer: CharArray, offset: Int, count: Int): Int {
                if (remaining == 0) return -1
                val used = minOf(count, remaining)
                buffer.fill('x', offset, offset + used)
                remaining -= used
                return used
            }
            override fun close() = Unit
        })
        assertTrue(capture.snapshot().startsWith("x".repeat(14_000) + "\n..."))
        assertTrue(capture.snapshot().length < 14_100)
    }

    @Test fun captureNormalizesLineEndingsAndKeepsUnicodeValid() {
        val normal = BoundedProcessCapture(40)
        normal.drain(StringReader("a\r\nb\rc\n"))
        assertEquals("a\nb\nc", normal.snapshot())
        val unicode = BoundedProcessCapture(2)
        unicode.drain(StringReader("a😀z"))
        assertTrue(unicode.snapshot().startsWith("a\n..."))
    }

    @Test fun paginatedReadPreservesContentAndFullFileHash() {
        val file = File.createTempFile("agent-page", ".txt")
        try {
            val source = "a\r\n\né😀\r" + "x".repeat(20_000)
            file.writeText(source)
            for (start in 1..5) {
                val actual = readAgentFilePage(file, start, start + 1, 64_000)
                assertEquals(readAgentTextPage(source, start, start + 1), actual.page)
                if (actual.page.longLine) assertEquals(source.indexOf('x'), actual.longLineOffset)
                val hash = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
                    .joinToString("") { "%02x".format(it) }
                assertEquals(hash, actual.hash)
            }
            assertTrue(runCatching { readAgentFilePage(file, 1, 1, 1) }.isFailure)
        } finally {
            file.delete()
        }
    }
}
