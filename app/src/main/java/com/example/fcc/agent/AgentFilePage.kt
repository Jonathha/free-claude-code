package com.example.fcc.agent

import java.io.File
import java.io.FilterInputStream
import java.io.InputStreamReader
import java.security.DigestInputStream
import java.security.MessageDigest
import java.nio.charset.CodingErrorAction

internal data class AgentFilePage(val page: AgentTextPage, val hash: String, val longLineOffset: Int? = null)

internal fun readAgentFilePage(file: File, start: Int, end: Int, maxBytes: Long, limit: Int = 15_000): AgentFilePage {
    val digest = MessageDigest.getInstance("SHA-256")
    val out = StringBuilder()
    val line = StringBuilder()
    var total = 0
    var last = start - 1
    var full = false
    var longLine = false
    var lineOverflow = false
    var hasChars = false
    var skipLf = false
    var offset = 0
    var lineStartOffset = 0
    var longLineOffset: Int? = null
    fun wanted() = !full && total + 1 in start..end
    fun finishLine() {
        total++
        if (!full && total in start..end) {
            val prefix = "$total: "
            if (lineOverflow || prefix.length + line.length + 1 > limit) {
                full = true; longLine = true; longLineOffset = lineStartOffset
            } else if (out.length + prefix.length + line.length + 1 > limit) {
                full = true
            } else {
                out.append(prefix).append(line).append('\n'); last = total
            }
        }
        line.setLength(0); lineOverflow = false; hasChars = false
    }
    val bounded = object : FilterInputStream(file.inputStream()) {
        private var count = 0L
        private fun account(n: Int) { if (n > 0) { count += n; require(count <= maxBytes) { "Arquivo excedeu o limite durante a leitura." } } }
        override fun read(): Int = super.read().also { if (it >= 0) account(1) }
        override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also(::account)
    }
    val decoder = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
    InputStreamReader(DigestInputStream(bounded, digest), decoder).use { reader ->
        val chunk = CharArray(4096)
        while (true) {
            val count = reader.read(chunk)
            if (count < 0) break
            for (i in 0 until count) {
                val ch = chunk[i]
                offset++
                if (skipLf && ch == '\n') { skipLf = false; lineStartOffset = offset; continue }
                skipLf = ch == '\r'
                if (ch == '\r' || ch == '\n') {
                    finishLine()
                    lineStartOffset = offset
                } else {
                    hasChars = true
                    if (wanted()) { if (line.length < limit) line.append(ch) else lineOverflow = true }
                }
            }
        }
        if (hasChars) finishLine()
    }
    val hash = digest.digest().joinToString("") { "%02x".format(it) }
    return AgentFilePage(AgentTextPage(out.toString(), last, total, longLine), hash, longLineOffset)
}
