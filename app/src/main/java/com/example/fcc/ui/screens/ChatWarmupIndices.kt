package com.example.fcc.ui.screens

/** Nearby items first, with a bounded window independent of the history size. */
internal fun chatWarmupIndices(count: Int, firstVisible: Int, lastVisible: Int): List<Int> {
    if (count <= 0) return emptyList()
    val first = firstVisible.coerceIn(0, count - 1)
    val last = lastVisible.coerceIn(first, count - 1)
    return buildList {
        for (index in first - 1 downTo maxOf(0, first - 8)) add(index)
        for (index in last + 1..minOf(count - 1, last + 4)) add(index)
        for (index in first..minOf(last, first + 7)) add(index)
    }
}
