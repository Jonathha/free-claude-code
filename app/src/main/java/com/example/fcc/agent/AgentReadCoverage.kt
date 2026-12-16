package com.example.fcc.agent

internal const val MAX_EDITABLE_FILE_BYTES = 2 * 1024 * 1024
internal const val MAX_READ_FILE_BYTES = 8 * 1024 * 1024

internal fun mergeReadRanges(ranges: List<IntRange>): List<IntRange> {
    val merged = mutableListOf<IntRange>()
    for (range in ranges.filterNot { it.isEmpty() }.sortedBy { it.first }) {
        val previous = merged.lastOrNull()
        if (previous != null && range.first.toLong() <= previous.last.toLong() + 1) {
            merged[merged.lastIndex] = previous.first..maxOf(previous.last, range.last)
        } else {
            merged += range
        }
    }
    return merged
}

internal fun lineReadOffsets(text: String, ranges: List<IntRange>): List<IntRange> {
    val offsets = mutableListOf<IntRange>()
    var rangeIndex = 0
    var line = 1
    var cursor = 0
    var first = -1
    while (cursor < text.length && rangeIndex < ranges.size) {
        val start = cursor
        while (cursor < text.length && text[cursor] != '\r' && text[cursor] != '\n') cursor++
        if (cursor < text.length && text[cursor++] == '\r' && text.getOrNull(cursor) == '\n') cursor++
        val range = ranges[rangeIndex]
        if (line in range) {
            if (first < 0) first = start
            if (line == range.last || cursor == text.length) {
                offsets += first until cursor
                first = -1
                rangeIndex++
            }
        }
        line++
    }
    return offsets
}

/** Preserve only observed portions; multiple edits with unread gaps are conservatively invalidated. */
internal fun mapReadOffsetsAfterEdit(before: String, after: String, observed: List<IntRange>): List<IntRange> {
    var prefix = 0
    val minLength = minOf(before.length, after.length)
    while (prefix < minLength && before[prefix] == after[prefix]) prefix++
    var suffix = 0
    while (suffix < minLength - prefix &&
        before[before.lastIndex - suffix] == after[after.lastIndex - suffix]) suffix++
    val oldEnd = before.length - suffix
    val newEnd = after.length - suffix
    val shift = newEnd - oldEnd
    val mapped = mutableListOf<IntRange>()
    for (range in observed) {
        val head = range.first..minOf(range.last, prefix - 1)
        if (!head.isEmpty()) mapped += head
        val tail = maxOf(range.first, oldEnd)..range.last
        if (!tail.isEmpty()) mapped += (tail.first + shift)..(tail.last + shift)
    }
    if (newEnd > prefix && (oldEnd == prefix || observed.any { prefix in it && oldEnd - 1 in it }))
        mapped += prefix until newEnd
    return mergeReadRanges(mapped)
}
