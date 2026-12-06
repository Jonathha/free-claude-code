package com.example.fcc.ui.components

import java.net.URI

internal data class ChatSourceLink(
    val title: String,
    val url: String,
    val host: String,
)

private val MARKDOWN_SOURCE_LINK = Regex("""(`+)[^\n]*?\1(?!`)|\[([^\]\n]+)]\((https?://[^)\s]+)\)""")
// During streaming, keep the label visible until the closing parenthesis turns it into a chip.
private val STREAMING_LINK = Regex(MARKDOWN_SOURCE_LINK.pattern + """|\[([^\]\n]+)]\(https?://[^)\s]*\z""")

internal fun streamingSourceText(raw: String): String =
    STREAMING_LINK.replace(raw) { match -> match.groups[4]?.value ?: match.value }

private const val SOURCE_LABEL = "Fonte:"

private fun MatchResult.sourceLink(): ChatSourceLink? {
    val title = groupValues[2].trim().removePrefix(SOURCE_LABEL).trim()
    val url = groupValues[3]
    val host = runCatching { URI(url).host }.getOrNull()?.removePrefix("www.")
    if (title.isBlank() || host.isNullOrBlank()) return null
    return ChatSourceLink(title = title, url = url, host = host)
}

internal fun extractChatSourceLinks(markdown: String): List<ChatSourceLink> =
    MARKDOWN_SOURCE_LINK.findAll(markdown).mapNotNull { it.sourceLink() }.distinctBy { it.url }.toList()

private data class SourceEdit(val start: Int, val end: Int, val label: String? = null)
private data class SourceGroup(
    val start: Int,
    var onlySources: Boolean = true,
    var hasSource: Boolean = false,
    var needsSource: Boolean = false,
) {
    fun addSource() {
        hasSource = true
        needsSource = false
    }
}

private val SOURCE_CONNECTOR = Regex("""(?:e|and)(?=[ \t])""", RegexOption.IGNORE_CASE)

internal fun removeSourceMarkdownLinks(markdown: String): String {
    val groups = ArrayDeque<SourceGroup>()
    val edits = mutableListOf<SourceEdit>()
    var cursor = 0

    fun finishGroup(end: Int) {
        val group = groups.removeLastOrNull() ?: return
        if (group.onlySources && group.hasSource && !group.needsSource) {
            edits += SourceEdit(group.start, end)
            groups.lastOrNull()?.addSource()
        } else {
            groups.lastOrNull()?.onlySources = false
        }
    }

    fun scanUntil(end: Int) {
        while (cursor < end) {
            val position = cursor
            val char = markdown[cursor++]
            val group = groups.lastOrNull()
            when {
                char == '\\' && cursor < end && markdown[cursor] in "\\()" -> {
                    group?.onlySources = false
                    cursor++
                }
                char == '(' -> groups.addLast(SourceGroup(position))
                char == ')' -> finishGroup(cursor)
                group == null || !group.onlySources -> Unit
                char.isWhitespace() || char in ",;·&" -> Unit
                group.hasSource && !group.needsSource && markdown.getOrNull(position - 1)?.isWhitespace() == true -> {
                    val connector = SOURCE_CONNECTOR.matchAt(markdown, position)
                    if (connector == null || connector.range.last >= end) group.onlySources = false
                    else {
                        group.needsSource = true
                        cursor = connector.range.last + 1
                    }
                }
                else -> group.onlySources = false
            }
        }
    }

    for (match in MARKDOWN_SOURCE_LINK.findAll(markdown)) {
        val start = match.range.first
        val end = match.range.last + 1
        scanUntil(start)
        val source = match.sourceLink()
        val label = match.groupValues[2]
        if (source != null && label.trim().startsWith(SOURCE_LABEL)) {
            edits += SourceEdit(start, end)
            groups.lastOrNull()?.addSource()
        } else {
            if (source != null) edits += SourceEdit(start, end, label)
            groups.lastOrNull()?.onlySources = false
        }
        cursor = end
    }
    if (edits.isEmpty()) return markdown
    scanUntil(markdown.length)
    // While streaming, a complete citation can arrive before the outer closing parenthesis.
    while (groups.isNotEmpty()) finishGroup(markdown.length)
    return applySourceEdits(markdown, edits)
}

private fun Char.isInlineSpace(): Boolean = isWhitespace() && this != '\n' && this != '\r'

private fun applySourceEdits(markdown: String, edits: List<SourceEdit>): String = buildString {
    var cursor = 0
    for (edit in edits.sortedWith(compareBy<SourceEdit> { it.start }.thenByDescending { it.end })) {
        if (edit.start < cursor) continue
        append(markdown, cursor, edit.start)
        cursor = edit.end
        if (edit.label != null) {
            append(edit.label)
            continue
        }
        var after = cursor
        while (markdown.getOrNull(after)?.isInlineSpace() == true) after++
        val next = markdown.getOrNull(after)
        if (next == null || next in ".,;:!?)]}") {
            while (lastOrNull()?.isInlineSpace() == true) setLength(length - 1)
            cursor = after
        } else if (isEmpty() || lastOrNull()?.isWhitespace() == true) {
            cursor = after
        }
    }
    append(markdown, cursor, markdown.length)
}
