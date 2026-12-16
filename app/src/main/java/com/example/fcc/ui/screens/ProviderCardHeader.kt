package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fcc.model.ProviderDescriptor
import com.example.fcc.ui.components.StatusPill
import com.example.fcc.ui.components.StatusTone
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ProviderCardHeader(
    provider: ProviderDescriptor,
    configured: Boolean,
    keysCount: Int,
    discoveredCount: Int,
) {
    val colors = LocalFccColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = provider.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textStrong,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(provider.providerId)
                    if (keysCount > 0) append(" • $keysCount chave(s)")
                    if (discoveredCount > 0) append(" • $discoveredCount modelos")
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        StatusPill(
            label = if (configured) "Conectado" else if (provider.isLocal) "Local" else "Configurar",
            tone = if (configured) StatusTone.SUCCESS else if (provider.isLocal) StatusTone.INFO else StatusTone.NEUTRAL,
        )
    }
}
