package com.example.fcc.agent

import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

internal class FileReadVersions {
    private data class Version(val hash: String, val complete: Boolean, val ranges: List<IntRange> = emptyList())
    private val versions = ConcurrentHashMap<String, Version>()

    fun record(file: File, bytes: ByteArray, complete: Boolean) {
        val hash = hash(bytes)
        versions.compute(file.canonicalPath) { _, previous ->
            val same = previous?.takeIf { it.hash == hash }
            Version(hash, complete || same?.complete == true, same?.ranges.orEmpty())
        }
    }

    fun recordRead(file: File, bytes: ByteArray, first: Int, last: Int, total: Int) {
        recordReadDigest(file, hash(bytes), first, last, total)
    }

    fun recordReadDigest(file: File, hash: String, first: Int, last: Int, total: Int) {
        if (total > 0 && first > last) return
        versions.compute(file.canonicalPath) { _, previous ->
            val same = previous?.takeIf { it.hash == hash }
            val ranges = mergeReadRanges(same?.ranges.orEmpty() + listOf(first..last))
            val complete = total == 0 || (ranges.size == 1 && ranges.first().first == 1 && ranges.first().last >= total)
            Version(hash, complete || same?.complete == true, ranges)
        }
    }

    fun requireCurrent(file: File, bytes: ByteArray, complete: Boolean = false) {
        val known = current(file, bytes)
        require(!complete || known.complete) { "Leia o arquivo completo antes de sobrescrever, ou use edit_file." }
    }

    fun readRangesForEdit(file: File, bytes: ByteArray): List<IntRange> = current(file, bytes).ranges

    private fun current(file: File, bytes: ByteArray): Version {
        val known = versions[file.canonicalPath]
        require(known != null && known.hash == hash(bytes)) {
            "Leia o arquivo novamente antes de alterá-lo: conteúdo não lido ou modificado."
        }
        return known
    }

    private fun hash(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}

internal fun decodeEditableText(bytes: ByteArray): String =
    Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
