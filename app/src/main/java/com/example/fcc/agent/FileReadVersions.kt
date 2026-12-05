package com.example.fcc.agent

import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

internal class FileReadVersions {
    private data class Version(val hash: String, val complete: Boolean)
    private val versions = ConcurrentHashMap<String, Version>()

    fun record(file: File, bytes: ByteArray, complete: Boolean) {
        val hash = hash(bytes)
        versions.compute(file.canonicalPath) { _, previous ->
            Version(hash, complete || (previous != null && previous.hash == hash && previous.complete))
        }
    }

    fun requireCurrent(file: File, bytes: ByteArray, complete: Boolean = false) {
        val known = versions[file.canonicalPath]
        require(known != null && known.hash == hash(bytes)) {
            "Leia o arquivo novamente antes de alterá-lo: conteúdo não lido ou modificado."
        }
        require(!complete || known.complete) { "Leia o arquivo completo antes de sobrescrever, ou use edit_file." }
    }

    private fun hash(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}

internal fun decodeEditableText(bytes: ByteArray): String =
    Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
