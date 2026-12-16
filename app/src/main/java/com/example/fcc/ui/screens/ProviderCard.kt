package com.example.fcc.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ProviderDescriptor
import com.example.fcc.proxy.ProviderCheckResult
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ProviderCard(
    provider: ProviderDescriptor,
    config: FccConfig,
    lastCheck: ProviderCheckResult?,
    onSelect: (ProviderDescriptor) -> Unit,
) {
    val colors = LocalFccColors.current
    val configured = provider.isConfigured(config)
    val keysCount = config.apiKeysFor(provider.providerId).size
    val discoveredCount = config.discoveredModels[provider.providerId]?.size ?: 0
    Surface(
        modifier = Modifier.fillMaxWidth().clickable { onSelect(provider) }.testTag("provider_card_${provider.providerId}"),
        shape = RoundedCornerShape(12.dp),
        color = colors.card,
        border = BorderStroke(
            width = 1.dp,
            color = if (configured) colors.accent.copy(alpha = 0.45f) else colors.lineStrong,
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            ProviderCardHeader(provider, configured, keysCount, discoveredCount)
            ProviderCardExtras(provider, lastCheck)
        }
    }
}
