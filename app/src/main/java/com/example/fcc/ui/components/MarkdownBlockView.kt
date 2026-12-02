package com.example.fcc.ui.components

import androidx.compose.runtime.Composable
import com.example.ui.theme.FccSemanticColors

@Composable
internal fun MarkdownBlockView(block: MarkdownBlock, colors: FccSemanticColors) {
    when (block) {
        is MarkdownBlock.Paragraph -> MarkdownParagraphBlock(block.text, colors)
        is MarkdownBlock.Heading -> MarkdownHeadingBlock(block.level, block.text, colors)
        is MarkdownBlock.BulletList -> MarkdownBulletBlock(block.items, colors)
        is MarkdownBlock.NumberedList -> MarkdownNumberedBlock(block.items, colors)
        is MarkdownBlock.Quote -> MarkdownQuoteBlock(block.text, colors)
        is MarkdownBlock.Divider -> MarkdownDividerBlock(colors)
        is MarkdownBlock.CodeBlock -> NamedCodeBlockCard(block = block)
    }
}
