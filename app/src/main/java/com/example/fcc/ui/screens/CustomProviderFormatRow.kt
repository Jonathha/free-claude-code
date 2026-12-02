package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CustomProviderFormatRow(apiFormat: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("openai_chat", "anthropic_messages", "gemini").forEach { fmt ->
            FilterChip(
                selected = apiFormat == fmt,
                onClick = { onSelect(fmt) },
                label = { Text(fmt) },
            )
        }
    }
}
