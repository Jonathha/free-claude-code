package com.example.fcc.ui.components

internal fun parseParagraphBlock(
    lines: List<String>,
    start: Int,
): Pair<MarkdownBlock.Paragraph?, Int> {
    val paraLines = mutableListOf<String>()
    var i = start
    while (i < lines.size) {
        val cur = lines[i]
        val curTrim = cur.trim()
        if (isStructuralLine(curTrim)) break
        paraLines += cur
        i++
    }
    val block = if (paraLines.isNotEmpty()) {
        MarkdownBlock.Paragraph(paraLines.joinToString("\n"))
    } else {
        null
    }
    return block to i
}

internal fun isStructuralLine(curTrim: String): Boolean =
    curTrim.isEmpty() ||
        curTrim.startsWith("```") ||
        curTrim == "---" ||
        curTrim == "***" ||
        curTrim.startsWith(">") ||
        HEADING_REGEX.matches(curTrim) ||
        BULLET_REGEX.matches(curTrim) ||
        NUMBERED_REGEX.matches(curTrim)
