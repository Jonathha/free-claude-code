package com.example.fcc.agent

/** Exact, non-overlapping replacement; never guesses at a missing or ambiguous match. */
internal fun replaceExactFileText(
    text: String, old: String, replacement: String, all: Boolean,
    checkMatch: ((Int, Int) -> Unit)? = null,
): String {
    require(old.isNotEmpty()) { "old_string não pode ser vazio." }
    var count = 0
    var cursor = 0
    while (true) {
        val index = text.indexOf(old, cursor)
        if (index < 0) break
        count++
        cursor = index + old.length
    }
    require(count > 0) { "Trecho não encontrado. Leia o arquivo novamente." }
    require(all || count == 1) { "Trecho ambíguo ($count ocorrências). Inclua mais contexto." }
    if (checkMatch != null) {
        cursor = 0
        repeat(count) {
            val index = text.indexOf(old, cursor)
            cursor = index + old.length
            checkMatch(index, cursor)
        }
    }
    return if (all) text.replace(old, replacement) else text.replaceFirst(old, replacement)
}

internal fun exactEditWithLineEndings(
    text: String, old: String, replacement: String, all: Boolean, readRanges: List<IntRange>,
    readOffsets: List<IntRange> = emptyList(),
): String {
    val useCrLf = text.contains("\r\n") && !text.replace("\r\n", "").contains('\n') && !old.contains('\r')
    val match = if (useCrLf) old.replace("\n", "\r\n") else old
    val result = if (useCrLf) replacement.replace("\r\n", "\n").replace("\n", "\r\n") else replacement
    var cursor = 0
    var line = 1
    fun lineAt(offset: Int): Int {
        while (cursor < offset) {
            val char = text[cursor++]
            if (char == '\n' || (char == '\r' && text.getOrNull(cursor) != '\n')) line++
        }
        return line
    }
    val combinedReadOffsets by lazy {
        if (readRanges.isEmpty() || readOffsets.isEmpty()) emptyList()
        else mergeReadRanges(readOffsets + lineReadOffsets(text, readRanges))
    }
    return replaceExactFileText(text, match, result, all) { start, end ->
        val first = lineAt(start)
        val lastChar = text[end - 1]
        val atLineEnd = lastChar == '\n' || (lastChar == '\r' && text.getOrNull(end) != '\n')
        val joinsNextLine = end < text.length && atLineEnd &&
            result.lastOrNull() != '\r' && result.lastOrNull() != '\n'
        val last = lineAt(if (joinsNextLine) end else end - 1)
        val lastOffset = if (joinsNextLine) {
            val nextBreak = text.indexOfAny(charArrayOf('\r', '\n'), end)
            if (nextBreak < 0) text.lastIndex else nextBreak +
                (if (text[nextBreak] == '\r' && text.getOrNull(nextBreak + 1) == '\n') 1 else 0)
        } else end - 1
        require(readRanges.any { first in it && last in it } ||
            readOffsets.any { start in it && lastOffset in it } ||
            combinedReadOffsets.any { start in it && lastOffset in it }) {
            "Leia as linhas $first..$last com read_file (ou start_char=$start para linha extensa) antes de editar esse trecho."
        }
    }
}
