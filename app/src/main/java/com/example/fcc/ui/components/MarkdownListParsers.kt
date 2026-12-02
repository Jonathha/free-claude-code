package com.example.fcc.ui.components

internal fun parseBulletList(
    lines: List<String>,
    start: Int,
): Pair<MarkdownBlock.BulletList, Int> {
    val items = mutableListOf<String>()
    var i = start
    while (i < lines.size) {
        val cur = lines[i].trim()
        val match = BULLET_REGEX.matchEntire(cur) ?: break
        items += match.groupValues[1].trim()
        i++
    }
    return MarkdownBlock.BulletList(items) to i
}

internal fun parseNumberedList(
    lines: List<String>,
    start: Int,
): Pair<MarkdownBlock.NumberedList, Int> {
    val items = mutableListOf<Pair<Int, String>>()
    var i = start
    while (i < lines.size) {
        val cur = lines[i].trim()
        val match = NUMBERED_REGEX.matchEntire(cur) ?: break
        val num = match.groupValues[1].toIntOrNull() ?: (items.size + 1)
        items += (num to match.groupValues[2].trim())
        i++
    }
    return MarkdownBlock.NumberedList(items) to i
}
