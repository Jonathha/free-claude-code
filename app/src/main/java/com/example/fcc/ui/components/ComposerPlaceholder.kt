package com.example.fcc.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ComposerPlaceholder(isVoiceListening: Boolean) {
    val colors = LocalFccColors.current
    Text(
        text = if (isVoiceListening) "Ouvindo" else "Mensagem",
        style = MaterialTheme.typography.bodyLarge,
        color = if (isVoiceListening) colors.orange else colors.muted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
