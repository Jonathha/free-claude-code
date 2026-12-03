package com.example.fcc.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString

/**
 * Process-wide memo for finished markdown. LazyColumn disposes items that leave the screen, so a
 * plain `remember` re-parses a long answer every time it scrolls back into view, inside the scroll
 * frame. These caches survive that, and [prewarmChatMarkdown] fills them off the main thread.
 *
 * Streaming text is never stored here: it changes every token and would only evict finished entries.
 */
private class LruMemo<K : Any, V : Any>(private val maxEntries: Int) {
    private val map = object : LinkedHashMap<K, V>(maxEntries, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = size > maxEntries
    }

    fun getOrPut(key: K, compute: () -> V): V {
        synchronized(map) { map[key]?.let { return it } }
        val value = compute()
        synchronized(map) { map[key] = value }
        return value
    }
}

internal data class SourceSplit(val sources: List<ChatSourceLink>, val text: String)

private data class InlineKey(val raw: String, val codeBg: Color, val codeFg: Color)

private val parsedMemo = LruMemo<String, List<MarkdownBlock>>(maxEntries = 160)
private val sourcesMemo = LruMemo<String, SourceSplit>(maxEntries = 1500)
private val inlineMemo = LruMemo<InlineKey, AnnotatedString>(maxEntries = 1500)

internal fun cachedChatMarkdown(text: String): List<MarkdownBlock> =
    parsedMemo.getOrPut(text) { parseChatMarkdown(text) }

private fun computeSourceSplit(raw: String): SourceSplit {
    val sources = extractChatSourceLinks(raw)
    return if (sources.isEmpty()) SourceSplit(sources, raw) else SourceSplit(sources, removeSourceMarkdownLinks(raw).trimEnd())
}

private fun cachedSourceSplit(raw: String): SourceSplit = sourcesMemo.getOrPut(raw) { computeSourceSplit(raw) }

private fun cachedInline(raw: String, codeBg: Color, codeFg: Color): AnnotatedString =
    inlineMemo.getOrPut(InlineKey(raw, codeBg, codeFg)) { buildInlineMarkdownString(raw, codeBg, codeFg) }

/** True while the surrounding markdown is still streaming; set by [ChatMarkdownContent]. */
internal val LocalMarkdownStreaming = compositionLocalOf { false }

/**
 * Called by [ChatMarkdownContent] after each streamed update is composed, before that frame's layout,
 * so the chat list can follow the growing answer in the same frame instead of one frame late.
 */
val LocalStreamingContentChanged = staticCompositionLocalOf<(() -> Unit)?> { null }

@Composable
internal fun rememberSourceSplit(raw: String): SourceSplit {
    val streaming = LocalMarkdownStreaming.current
    return remember(raw, streaming) { if (streaming) computeSourceSplit(raw) else cachedSourceSplit(raw) }
}

@Composable
internal fun rememberInlineMarkdown(raw: String, codeBg: Color, codeFg: Color): AnnotatedString {
    val streaming = LocalMarkdownStreaming.current
    return remember(raw, codeBg, codeFg, streaming) {
        if (streaming) buildInlineMarkdownString(raw, codeBg, codeFg) else cachedInline(raw, codeBg, codeFg)
    }
}

/**
 * Computes, off the main thread, everything the block renderers would compute for [text], with the
 * same keys they use, so scrolling a finished answer into view only does cache lookups.
 */
internal fun prewarmChatMarkdown(text: String, codeBg: Color, codeFg: Color) {
    fun warmInlineWithSources(raw: String) {
        val split = cachedSourceSplit(raw)
        if (split.text.isNotBlank()) cachedInline(split.text, codeBg, codeFg)
    }
    cachedChatMarkdown(text).forEach { block ->
        when (block) {
            is MarkdownBlock.Paragraph -> warmInlineWithSources(block.text)
            is MarkdownBlock.Heading -> warmInlineWithSources(block.text)
            is MarkdownBlock.Quote -> warmInlineWithSources(block.text)
            is MarkdownBlock.BulletList -> block.items.forEach(::warmInlineWithSources)
            is MarkdownBlock.NumberedList -> block.items.forEach { warmInlineWithSources(it.second) }
            is MarkdownBlock.Divider, is MarkdownBlock.CodeBlock -> Unit
        }
    }
}
