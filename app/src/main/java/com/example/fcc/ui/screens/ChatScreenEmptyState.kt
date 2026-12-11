package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.model.FccConfig
import com.example.fcc.ui.components.ConnectInitialTarget
import com.example.fcc.update.ReleaseHomeCards
import com.example.fcc.update.releaseInterface

@Composable
internal fun ColumnScope.ChatScreenEmptyState(
    config: FccConfig,
    hasAnyAccount: Boolean,
    onOpenModelPicker: () -> Unit,
    onOpenConnect: (ConnectInitialTarget) -> Unit,
    onOpenAdvancedProviders: () -> Unit,
    onStarterPromptClick: (String) -> Unit,
) {
    val appearance = releaseInterface()
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy((appearance?.spacingDp ?: 16).dp),
        ) {
            ChatEmptyWelcome(appearance?.welcome ?: "Como posso ajudar?")
            ReleaseHomeCards()
            ChatEmptyModelChip(config = config, onOpenModelPicker = onOpenModelPicker)
            if (!hasAnyAccount) {
                ChatEmptyAccountCard(
                    onOpenConnect = onOpenConnect,
                    onOpenAdvancedProviders = onOpenAdvancedProviders,
                )
            }
        }
    }
}
