package com.example.fcc.ui.components

internal fun parseSimpleBlock(
    lines: List<String>,
    i: Int,
    trimmed: String,
): Pair<MarkdownBlock, Int>? {
    if (trimmed == "---" || trimmed == "***" || trimmed == "___") {
        return MarkdownBlock.Divider to i + 1
    }
    val headingMatch = HEADING_REGEX.matchEntire(trimmed)
    if (headingMatch != null) {
        val level = headingMatch.groupValues[1].length.coerceIn(1, 3)
        val title = headingMatch.groupValues[2].trim()
        return MarkdownBlock.Heading(level, title) to i + 1
    }
    if (trimmed.startsWith(">")) return parseQuoteBlock(lines, i)
    if (BULLET_REGEX.matches(trimmed)) return parseBulletList(lines, i)
    if (NUMBERED_REGEX.matches(trimmed)) return parseNumberedList(lines, i)
    return null
}
