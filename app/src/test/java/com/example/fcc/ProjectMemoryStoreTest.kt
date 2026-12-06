package com.example.fcc

import com.example.fcc.memory.*
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ProjectMemoryStoreTest {
    @get:Rule val dir = TemporaryFolder()
    private fun store(file: File = File(dir.root, "memory.json"), sensitive: (String) -> Boolean = { false }) =
        ProjectMemoryStore(file, sensitive)

    @Test fun notesSurviveReopeningAndSearchIsScoped() {
        val initial = store()
        val first = initial.save("workspace:a", "Use Compose no arquivo de layout.", initial.epoch())
        initial.save("workspace:b", "Use XML no arquivo de layout.", initial.epoch())
        val reopened = store()
        assertEquals(listOf(first), reopened.search("workspace:a", "layout"))
        assertTrue(reopened.search("workspace:c", "layout").isEmpty())
        assertTrue(reopened.search("workspace:a", "").isEmpty())
        assertFalse(reopened.hasNotes("workspace:c"))
        assertTrue(reopened.hasNotes("workspace:a"))
        assertEquals(2, reopened.count())
        assertTrue(reopened.contains(first.id))
    }

    @Test fun searchLimitsTheContextAndMarksExcerpts() {
        val memory = store()
        repeat(9) {
            memory.save("a", "Compose linha $it " + "🚀".repeat(1_500), memory.epoch())
        }
        val matches = memory.search("a", "Compose", Int.MAX_VALUE)
        assertTrue(matches.size in 2..8)
        assertTrue(matches.sumOf { memoryCodePoints(it.text) } <= 4_000)
        assertTrue(matches.all { it.isExcerpt && it.text.contains("Compose") })
        assertTrue(memory.snapshot().entries.none { it.isExcerpt })
    }

    @Test fun quotaCountsUnicodeScalarsAndUpdateChecksScopeAndVersion() {
        val memory = store()
        val epoch = memory.epoch()
        val below = "🚀".repeat(MAX_PROJECT_MEMORY_CODE_POINTS - 1)
        val note = memory.save("a", below, epoch)
        assertEquals(49_999, memory.snapshot().used)
        val full = memory.update("a", note.id, note.version, below + "✨", epoch)
        assertEquals(50_000, memory.snapshot().used)
        assertTrue(runCatching { memory.save("b", "a", epoch) }.isFailure)
        assertTrue(runCatching { memory.update("a", full.id, full.version, below + "✨🚀", epoch) }.isFailure)
        assertTrue(runCatching { memory.update("b", full.id, full.version, "a", epoch) }.isFailure)
        val edited = memory.update("a", full.id, full.version, "a", epoch)
        assertEquals(full.id, edited.id)
        assertEquals(full.version + 1, edited.version)
        assertEquals(1, memory.snapshot().used)
        assertTrue(runCatching { memory.update("a", full.id, full.version, "b", epoch) }.isFailure)
        assertFalse(memory.delete(edited.id, full.version))
        assertEquals(edited, memory.snapshot().entries.single())
    }

    @Test fun deletionInvalidatesRunningTurnsAcrossReopen() {
        val memory = store()
        val started = memory.epoch()
        val note = memory.save("a", "decisão", started)
        assertTrue(memory.delete(note.id, note.version))
        val reopened = store()
        assertTrue(runCatching { reopened.save("a", "decisão", started) }.isFailure)
        val restart = reopened.epoch()
        reopened.clear()
        assertTrue(runCatching { store().save("a", "decisão", restart) }.isFailure)
        assertEquals(0, store().snapshot().used)
    }

    @Test fun rejectsSecretsAndCommonSensitivePatternsAndFailsClosed() {
        var vaultAvailable = true
        var secretNowKnown = false
        val memory = store(sensitive = { text ->
            check(vaultAvailable)
            secretNowKnown && text.contains("turquesa-interno")
        })
        val epoch = memory.epoch()
        memory.save("a", "Componente turquesa-interno", epoch)
        secretNowKnown = true
        for (blocked in listOf("turquesa-interno", "exemplo@example.org", "CPF: 123.456.789-01", "senha=abc", "Bearer abcdefghijklmnop", "ghp_0123456789abcdef", "{{secret:SAMPLE}}")) {
            assertTrue(runCatching { memory.save("a", blocked, epoch) }.isFailure)
        }
        assertTrue(memory.search("a", "Componente").isEmpty())
        vaultAvailable = false
        assertTrue(runCatching { memory.save("a", "descrição neutra", epoch) }.isFailure)
    }

    @Test fun concurrentInstancesDoNotLoseNotes() {
        val memory = store()
        val epoch = memory.epoch()
        val pool = Executors.newFixedThreadPool(4)
        try {
            val writes = (1..24).map { index -> pool.submit<MemoryEntry> { store().save("a", "Nota $index", epoch) } }
            val ids = writes.map { it.get(15, TimeUnit.SECONDS).id }.toSet()
            assertEquals(24, ids.size)
            assertEquals(ids, memory.snapshot().entries.map { it.id }.toSet())
        } finally {
            pool.shutdownNow()
        }
    }

    @Test fun quotaCheckAndWriteAreAtomicAndDuplicateSaveIsIdempotent() {
        val memory = store()
        val epoch = memory.epoch()
        val first = memory.save("a", "a".repeat(49_999), epoch)
        assertEquals(first, store().save("a", first.text, epoch))
        val pool = Executors.newFixedThreadPool(2)
        try {
            val writes = listOf("b", "c").map { text ->
                pool.submit<Boolean> { runCatching { store().save("b", text, epoch) }.isSuccess }
            }
            assertEquals(1, writes.count { it.get(15, TimeUnit.SECONDS) })
            assertEquals(50_000, memory.snapshot().used)
            assertEquals(2, memory.snapshot().entries.size)
        } finally {
            pool.shutdownNow()
        }
    }

    @Test fun invalidStorageIsNotOverwrittenAndUncommittedFileIsDiscarded() {
        val file = File(dir.root, "broken.json").apply { writeText("{broken") }
        val partial = File(dir.root, "broken.json.interrupted.tmp").apply { writeText("uncommitted") }
        val memory = store(file)
        assertFalse(partial.exists())
        assertTrue(runCatching { memory.save("a", "texto", 0) }.isFailure)
        assertEquals("{broken", file.readText())
        memory.clear()
        assertTrue(store(file).snapshot().entries.isEmpty())
        assertTrue(runCatching { memory.save("a", "tarefa antiga", 0) }.isFailure)
    }

    @Test fun generatedUnicodeAndQuotaScenarios6000() {
        val random = Random(20261206)
        val scalars = intArrayOf(0x61, 0xE1, 0x301, 0x4E2D, 0x1F680, 0x10437, 0x10FFFF)
        repeat(6_000) { scenario ->
            val length = random.nextInt(1, 100)
            val text = buildString { repeat(length) { appendCodePoint(scalars[random.nextInt(scalars.size)]) } }
            assertEquals("Unicode scenario $scenario", length, memoryCodePoints(text))
            val used = MAX_PROJECT_MEMORY_CODE_POINTS - random.nextInt(0, 100)
            val removed = random.nextInt(0, 100)
            val expected = used - removed + length
            val result = runCatching { requireMemoryQuota(used, removed, memoryCodePoints(text)) }
            if (expected <= MAX_PROJECT_MEMORY_CODE_POINTS) assertEquals("Quota scenario $scenario", expected, result.getOrThrow())
            else assertTrue("Quota scenario $scenario", result.isFailure)
        }
        assertTrue(runCatching { memoryCodePoints("\uD800") }.isFailure)
        assertTrue(runCatching { memoryCodePoints("\uDC00") }.isFailure)
    }
}
