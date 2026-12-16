package com.example.fcc.ui.components

import androidx.compose.runtime.Immutable

@Immutable
sealed interface MarkdownBlock {
    data class Paragraph(val text: String) : MarkdownBlock
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class BulletList(val items: List<String>) : MarkdownBlock
    data class NumberedList(val items: List<Pair<Int, String>>) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data object Divider : MarkdownBlock
    data class CodeBlock(
        val language: String,
        val displayName: String,
        val code: String,
        val isOpenStream: Boolean,
    ) : MarkdownBlock
}
