package com.example.fcc.terminal

import java.io.Reader

internal class BoundedProcessCapture(private val limit: Int) {
    private val text = StringBuilder(minOf(limit, 4096))
    private var skipLf = false
    private var truncated = false

    fun drain(reader: Reader) {
        val chunk = CharArray(4096)
        while (true) {
            val count = reader.read(chunk)
            if (count < 0) break
            append(chunk, count)
        }
    }

    @Synchronized
    private fun append(chunk: CharArray, count: Int) {
        if (truncated) return
        for (i in 0 until count) {
            val ch = chunk[i]
            if (skipLf && ch == '\n') {
                skipLf = false
                continue
            }
            skipLf = ch == '\r'
            if (text.length >= limit) {
                truncated = true
                return
            }
            text.append(if (ch == '\r') '\n' else ch)
        }
    }

    @Synchronized
    fun snapshot(): String {
        val end = if (truncated && text.isNotEmpty() && text.last().isHighSurrogate()) text.length - 1 else text.length
        val prefix = text.substring(0, end).trimEnd()
        return if (truncated) "$prefix\n... [saída truncada em $limit caracteres]" else prefix
    }
}
