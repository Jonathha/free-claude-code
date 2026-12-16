package com.example.fcc.ui.components

internal class StreamingMarkdownParser {
    private var previous = ""
    private var lineStart = 0
    private var committedEnd = 0
    private var inFence = false
    private var committed = emptyList<MarkdownBlock>()
    private var tail = emptyList<MarkdownBlock>()

    fun parse(text: String): List<MarkdownBlock> {
        if (!text.startsWith(previous)) {
            previous = ""
            lineStart = 0
            committedEnd = 0
            inFence = false
            committed = emptyList()
            tail = emptyList()
        }
        val oldBoundary = committedEnd
        val oldLineStart = lineStart
        val wasInFence = inFence
        var boundary = committedEnd
        var newline = text.indexOf('\n', previous.length)
        while (newline >= 0) {
            val line = text.substring(lineStart, newline).trim()
            lineStart = newline + 1
            if (line.startsWith("```")) inFence = !inFence
            if (!inFence && line.isEmpty()) boundary = lineStart
            newline = text.indexOf('\n', lineStart)
        }
        if (boundary > committedEnd) {
            committed = committed + parseChatMarkdown(text.substring(committedEnd, boundary))
            committedEnd = boundary
        }
        val open = tail.lastOrNull() as? MarkdownBlock.CodeBlock
        val append = text.substring(previous.length)
        tail = if (
            oldBoundary == committedEnd && wasInFence && inFence &&
            open != null && open.isOpenStream &&
            previous.endsWith(open.code) && !previous.endsWith('\r') &&
            '\r' !in append &&
            text.substring(oldLineStart).lineSequence().none { it.trim().startsWith("```") }
        ) {
            tail.dropLast(1) + open.copy(code = open.code + append)
        } else {
            parseChatMarkdown(text.substring(committedEnd))
        }
        previous = text
        return committed + tail
    }
}
