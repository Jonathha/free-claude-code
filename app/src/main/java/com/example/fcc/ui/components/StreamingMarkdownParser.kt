package com.example.fcc.ui.components

internal class StreamingMarkdownParser {
    private var previous = ""
    private var lineStart = 0
    private var committedEnd = 0
    private var inFence = false
    private var committed = emptyList<MarkdownBlock>()

    fun parse(text: String): List<MarkdownBlock> {
        if (!text.startsWith(previous)) {
            previous = ""
            lineStart = 0
            committedEnd = 0
            inFence = false
            committed = emptyList()
        }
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
        previous = text
        return committed + parseChatMarkdown(text.substring(committedEnd))
    }
}
