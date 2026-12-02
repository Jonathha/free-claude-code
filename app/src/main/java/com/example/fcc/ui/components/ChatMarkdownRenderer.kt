package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
    val (blocks, sources) = if (isStreaming) {
        val parsed by produceState(emptyChatMarkdown, text) {
            value = withContext(Dispatchers.Default) { prepareChatMarkdown(text) }
        }
        parsed
    } else {
        remember(text) { prepareChatMarkdown(text) }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        blocks.forEach { block ->
            MarkdownBlockView(block = block, colors = colors)
        }
        ChatSourceChips(sources = sources)
    }
}

private fun prepareChatMarkdown(text: String) =
    parseChatMarkdown(removeSourceMarkdownLinks(text)) to extractChatSourceLinks(text)

private val emptyChatMarkdown = prepareChatMarkdown("")
