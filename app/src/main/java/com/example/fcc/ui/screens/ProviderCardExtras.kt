package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.model.ProviderDescriptor
import com.example.fcc.proxy.ProviderCheckResult
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ProviderCardExtras(provider: ProviderDescriptor, lastCheck: ProviderCheckResult?) {
    val colors = LocalFccColors.current
    if (!provider.androidNote.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = provider.androidNote,
            style = MaterialTheme.typography.labelSmall,
            color = colors.warn,
        )
    }
    if (lastCheck != null) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = lastCheck.message,
            style = MaterialTheme.typography.labelSmall,
            color = if (lastCheck.ok) colors.accent else colors.error,
        )
    }
}
