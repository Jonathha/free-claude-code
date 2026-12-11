package com.example.fcc.update

import java.io.File
import java.io.InputStream
import java.security.MessageDigest

internal data class ReleaseBlock(val offset: Long, val size: Int, val hash: String)
internal data class ReleaseBlockKey(val size: Int, val hash: String)

internal object ReleaseDelta {
    const val MAP_BYTES = 256 * 1024
    private const val MIN = 128 * 1024
    private const val MAX = 1024 * 1024
    private const val MASK = (1L shl 19) - 1
    private val hashFormat = Regex("[0-9a-f]{64}")
    private val gear = LongArray(256) { value ->
        val bytes = MessageDigest.getInstance("SHA-256").digest(byteArrayOf(value.toByte()))
        (0 until 8).fold(0L) { acc, i -> (acc shl 8) or (bytes[i].toLong() and 255) }
    }

    fun parse(bytes: ByteArray, size: Long, hash: String): List<ReleaseBlock> {
        require(bytes.size in 1..MAP_BYTES && size in 1..APK_BYTES)
        require(bytes.all { it.toInt() in 32..126 || it == 10.toByte() })
        val lines = bytes.toString(Charsets.US_ASCII).split('\n')
        require(lines.size >= 4 && lines.last().isEmpty())
        require(lines[0] == "FCCDELTA1" && lines[1] == hash)
        var offset = 0L
        val blocks = lines.subList(2, lines.lastIndex).mapIndexed { index, line ->
            val fields = line.split(' ')
            require(fields.size == 2 && fields[0].length in 1..7 && fields[0].all { it in '0'..'9' })
            val length = requireNotNull(fields[0].toIntOrNull())
            require(length in 1..MAX && (index == lines.lastIndex - 3 || length >= MIN))
            require(hashFormat.matches(fields[1]) && length <= size - offset)
            ReleaseBlock(offset, length, fields[1]).also { offset += length }
        }
        require(offset == size)
        return blocks
    }

    fun scan(file: File, checkActive: () -> Unit): Map<ReleaseBlockKey, Long> {
        require(file.isFile && file.length() in 1..APK_BYTES)
        val result = HashMap<ReleaseBlockKey, Long>()
        file.inputStream().buffered().use { input ->
            chunks(input, checkActive) { block ->
                result.putIfAbsent(ReleaseBlockKey(block.size, block.hash), block.offset)
            }
        }
        return result
    }

    internal fun chunks(input: InputStream, checkActive: () -> Unit = {}, emit: (ReleaseBlock) -> Unit) {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        var offset = 0L
        var size = 0
        var rolling = 0L
        fun finish() {
            emit(ReleaseBlock(offset, size, digest.digest().hex()))
            offset += size
            size = 0
            rolling = 0
        }
        while (true) {
            checkActive()
            val n = input.read(buffer)
            if (n < 0) break
            var start = 0
            for (i in 0 until n) {
                rolling = (rolling shl 1) + gear[buffer[i].toInt() and 255]
                size++
                if (size >= MIN && ((rolling and MASK) == 0L || size == MAX)) {
                    digest.update(buffer, start, i + 1 - start)
                    finish()
                    start = i + 1
                }
            }
            digest.update(buffer, start, n - start)
        }
        if (size != 0) finish()
    }
}
