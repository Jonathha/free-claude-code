package com.example.fcc.ui.components

import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.runtime.Composable
import com.example.ui.theme.FccSemanticColors

@Composable
internal fun MarkdownBlockView(block: MarkdownBlock, colors: FccSemanticColors) {
    when (block) {
        is MarkdownBlock.Paragraph -> MarkdownWithSources(block.text) {
            MarkdownParagraphBlock(it, colors)
        }
        is MarkdownBlock.Heading -> MarkdownWithSources(block.text) {
            MarkdownHeadingBlock(block.level, it, colors)
        }
        is MarkdownBlock.BulletList -> MarkdownBulletBlock(block.items, colors)
        is MarkdownBlock.NumberedList -> MarkdownNumberedBlock(block.items, colors)
        is MarkdownBlock.Quote -> MarkdownWithSources(block.text) {
            MarkdownQuoteBlock(it, colors)
        }
        is MarkdownBlock.Divider -> MarkdownDividerBlock(colors)
        // Code cards were never inside a SelectionContainer; keep them out of the answer-wide one.
        is MarkdownBlock.CodeBlock -> DisableSelection {
            NamedCodeBlockCard(block = block.copy(code = block.code.withoutResearchCitations(),
                language = block.language.withoutResearchCitations(), displayName = block.displayName.withoutResearchCitations()))
        }
    }
}
