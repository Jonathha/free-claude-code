package com.example.fcc.ui.components

/**
 * Parses markdown into structured blocks cleanly and safely during live token streaming.
 * Supports named fenced blocks such as ```kotlin:MainActivity.kt or ```python title="script.py".
 */
fun parseChatMarkdown(raw: String): List<MarkdownBlock> {
    if (raw.isEmpty()) return emptyList()
    val lines = raw.replace("\r\n", "\n").split('\n')
    val blocks = mutableListOf<MarkdownBlock>()
    var i = 0

    while (i < lines.size) {
        val trimmed = lines[i].trim()
        if (trimmed.isEmpty()) {
            i++
            continue
        }
        if (trimmed.startsWith("```")) {
            val (block, next) = parseCodeFenceBlock(lines, i, trimmed)
            blocks += block
            i = next
            continue
        }
        val simple = parseSimpleBlock(lines, i, trimmed)
        if (simple != null) {
            blocks += simple.first
            i = simple.second
            continue
        }
        val (block, next) = parseParagraphBlock(lines, i)
        if (block != null) blocks += block
        i = next
    }

    return blocks
}
