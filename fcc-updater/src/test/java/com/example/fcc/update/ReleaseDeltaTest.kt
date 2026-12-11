package com.example.fcc.update

import java.io.ByteArrayInputStream
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseDeltaTest {
    private fun blocks(data: ByteArray): List<ReleaseBlock> = buildList {
        ReleaseDelta.chunks(ByteArrayInputStream(data)) { add(it) }
    }

    private fun map(data: ByteArray): ByteArray = (
        "FCCDELTA1\n${sha256(data)}\n" +
            blocks(data).joinToString("") { "${it.size} ${it.hash}\n" }
        ).toByteArray(Charsets.US_ASCII)

    @Test fun validatesExactCoverageAndRejectsInvalidMaps() {
        val data = ByteArray(2_500_000) { (it * 17).toByte() }
        val valid = map(data)
        val parsed = ReleaseDelta.parse(valid, data.size.toLong(), sha256(data))
        assertEquals(blocks(data), parsed)
        assertEquals(data.size.toLong(), parsed.sumOf { it.size.toLong() })
        assertTrue(runCatching { ReleaseDelta.parse(valid, data.size.toLong() + 1, sha256(data)) }.isFailure)
        assertTrue(runCatching { ReleaseDelta.parse(valid, data.size.toLong(), "0".repeat(64)) }.isFailure)
        assertTrue(runCatching { ReleaseDelta.parse(valid.copyOf(valid.size - 1), data.size.toLong(), sha256(data)) }.isFailure)
    }

    @Test fun scansAndReusesContentAfterAnInsertion() {
        val data = ByteArray(6_000_000)
        java.util.Random(37).nextBytes(data)
        val changed = data.copyOfRange(0, 700_000) + ByteArray(12345) + data.copyOfRange(700_000, data.size)
        val file = File.createTempFile("fcc-delta", ".apk")
        try {
            file.writeBytes(data)
            val local = ReleaseDelta.scan(file) {}
            val reused = blocks(changed).filter { ReleaseBlockKey(it.size, it.hash) in local }
            assertTrue(reused.sumOf { it.size } > data.size / 2)
            for (block in reused) {
                val offset = local.getValue(ReleaseBlockKey(block.size, block.hash)).toInt()
                assertEquals(block.hash, sha256(data.copyOfRange(offset, offset + block.size)))
            }
        } finally {
            file.delete()
        }
    }
}
