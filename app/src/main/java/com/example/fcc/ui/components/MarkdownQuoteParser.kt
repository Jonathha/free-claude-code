package com.example.fcc.ui.components

internal fun parseQuoteBlock(
    lines: List<String>,
    start: Int,
): Pair<MarkdownBlock.Quote, Int> {
    val quoteLines = mutableListOf<String>()
    var i = start
    while (i < lines.size && lines[i].trim().startsWith(">")) {
        quoteLines += lines[i].trim().removePrefix(">").trimStart()
        i++
    }
    return MarkdownBlock.Quote(quoteLines.joinToString("\n")) to i
}
