package com.example.fcc.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fcc.model.ModelFallbackEntry
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ModelConfigFallbackRow(
    fallbacks: SnapshotStateList<ModelFallbackEntry>,
    idx: Int,
    entry: ModelFallbackEntry,
) {
    val colors = LocalFccColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(10.dp),
        color = colors.card,
        border = BorderStroke(1.dp, colors.lineStrong),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "#${idx + 1} ${entry.model}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = colors.textStrong,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Chave #${entry.apiKeyNumber} • Esforço: ${entry.reasoning.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                )
            }
            if (idx > 0) {
                IconButton(onClick = {
                    val moved = fallbacks.removeAt(idx)
                    fallbacks.add(idx - 1, moved)
                }) {
                    Icon(Icons.Default.ArrowUpward, contentDescription = "Subir fallback")
                }
            }
            if (idx < fallbacks.lastIndex) {
                IconButton(onClick = {
                    val moved = fallbacks.removeAt(idx)
                    fallbacks.add(idx + 1, moved)
                }) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = "Descer fallback")
                }
            }
            IconButton(onClick = { fallbacks.removeAt(idx) }) {
                Icon(Icons.Default.Delete, contentDescription = "Remover fallback", tint = colors.error)
            }
        }
    }
}
