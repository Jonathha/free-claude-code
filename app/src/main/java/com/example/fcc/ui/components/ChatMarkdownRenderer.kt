package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ChatMarkdownContent(
    text: String,
    modifier: Modifier = Modifier,
    isStreaming: Boolean = false,
) {
    val colors = LocalFccColors.current
    val blocks = if (isStreaming) {
        val firstText = remember { text }
        val parser = remember { StreamingMarkdownParser() }
        val initial = remember { parser.parse(firstText) }
        val latest by rememberUpdatedState(text)
        val parsed by produceState(initial, parser) {
            var rendered = firstText
            snapshotFlow { latest }.collect { next ->
                if (next != rendered) {
                    value = withContext(Dispatchers.Default) { parser.parse(next) }
                    rendered = next
                }
            }
        }
        parsed
    } else {
        // Usually a cache hit: finished answers are pre-parsed off the main thread by the message list.
        remember(text) { cachedChatMarkdown(text) }
    }

    CompositionLocalProvider(LocalMarkdownStreaming provides isStreaming) {
        // One selection container for the whole answer instead of one per block: cheaper to set up
        // when an item scrolls in, and selection can span paragraphs.
        SelectionContainer {
            Column(
                modifier = modifier.fillMaxWidth(),
            ) {
                blocks.forEachIndexed { index, block ->
                    val spacing = markdownBlockSpacing(blocks.getOrNull(index - 1), block)
                    if (spacing > 0) Spacer(Modifier.height(spacing.dp))
                    MarkdownBlockView(block = block, colors = colors)
                }
            }
        }
    }
}

internal fun markdownBlockSpacing(previous: MarkdownBlock?, current: MarkdownBlock): Int = when {
    previous == null -> 0
    current is MarkdownBlock.Heading -> if (previous is MarkdownBlock.Heading) 8 else 22
    previous is MarkdownBlock.Heading -> 8
    previous is MarkdownBlock.Paragraph && current is MarkdownBlock.Paragraph -> 14
    else -> 14
}
