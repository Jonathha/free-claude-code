package com.example.fcc

import com.example.fcc.diagnostics.DiagnosticFiles
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

class DiagnosticFilesTest {
    @Test fun boundedSnapshotAcrossRotationAndFatalFiles() {
        val root = Files.createTempDirectory("fcc-snapshot").toFile()
        try {
            File(root, "events.previous.log").writeText((1..5000).joinToString("\n") { it.toString().padStart(5, '0') })
            File(root, "events.log").writeText("05001\n05002\n")
            File(root, "fatal-1.log").writeText("05003\n")
            val result = DiagnosticFiles.read(root)
            assertEquals(500, result.size)
            assertEquals("05003", result.first())
            assertEquals("04504", result.last())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun clearRemovesAllDiagnosticLogsAndPreservesOtherFiles() {
        val root = Files.createTempDirectory("fcc-diagnostic-test").toFile()
        try {
            val names = listOf("events.log", "events.previous.log") +
                (1..8).map { "fatal-$it.log" }
            names.forEach { File(root, it).writeText("old log") }
            val other = File(root, "unrelated.txt").apply { writeText("keep") }
            assertTrue(DiagnosticFiles.clear(root))
            assertTrue(names.none { File(root, it).exists() })
            assertEquals("keep", other.readText())
            assertTrue(DiagnosticFiles.read(root).isEmpty())
            assertTrue(DiagnosticFiles.clear(root))
            DiagnosticFiles.append(root, DiagnosticFiles.line("INFO", "Test", "new event"))
            assertTrue(DiagnosticFiles.read(root).single().contains("new event"))
        } finally {
            root.deleteRecursively()
        }
    }
}
