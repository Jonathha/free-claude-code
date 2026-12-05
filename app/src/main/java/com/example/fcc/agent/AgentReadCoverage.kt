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
