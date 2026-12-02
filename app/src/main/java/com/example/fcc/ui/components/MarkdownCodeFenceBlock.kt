package com.example.fcc.ui.components

internal fun parseCodeFenceBlock(
    lines: List<String>,
    start: Int,
    header: String,
): Pair<MarkdownBlock.CodeBlock, Int> {
    val info = header.removePrefix("```").trim()
    val (lang, name) = parseCodeFenceHeader(info)
    val codeLines = mutableListOf<String>()
    var closed = false
    var i = start + 1
    while (i < lines.size) {
        val inner = lines[i]
        if (inner.trim().startsWith("```")) {
            closed = true
            i++
            break
        }
        codeLines += inner
        i++
    }
    return MarkdownBlock.CodeBlock(
        language = lang,
        displayName = name,
        code = codeLines.joinToString("\n"),
        isOpenStream = !closed,
    ) to i
}
