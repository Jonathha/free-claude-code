package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                blocks.forEach { block ->
                    MarkdownBlockView(block = block, colors = colors)
                }
            }
        }
    }
}
