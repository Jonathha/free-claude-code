package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
fun ChatMarkdownContent(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFccColors.current
    val sources = remember(text) { extractChatSourceLinks(text) }
    val renderedMarkdown = remember(text) { removeSourceMarkdownLinks(text) }
    val blocks = remember(renderedMarkdown) { parseChatMarkdown(renderedMarkdown) }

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
