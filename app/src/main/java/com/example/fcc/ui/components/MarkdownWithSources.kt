package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

@Composable
internal fun MarkdownWithSources(raw: String, content: @Composable (String) -> Unit) {
    val split = rememberSourceSplit(raw)
    if (split.sources.isEmpty()) {
        content(split.text)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (split.text.isNotBlank()) content(split.text)
        DisableSelection {
            ChatSourceChips(split.sources)
        }
    }
}
