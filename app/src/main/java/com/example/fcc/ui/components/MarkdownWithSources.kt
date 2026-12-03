package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp

@Composable
internal fun MarkdownWithSources(raw: String, content: @Composable (String) -> Unit) {
    val sources = remember(raw) { extractChatSourceLinks(raw) }
    if (sources.isEmpty()) {
        content(raw)
        return
    }
    val text = remember(raw) { removeSourceMarkdownLinks(raw).trimEnd() }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (text.isNotBlank()) content(text)
        DisableSelection {
            ChatSourceChips(sources)
        }
    }
}
