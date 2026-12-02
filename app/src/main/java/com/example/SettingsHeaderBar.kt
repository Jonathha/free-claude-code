package com.example

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fcc.model.FccConfig
import com.example.fcc.proxy.ProxyServerState
import com.example.fcc.ui.FccViewModel

@Composable
internal fun SettingsHeaderBar(viewModel: FccViewModel, config: FccConfig, ui: AppUiState) {
    val serverState by viewModel.serverState.collectAsStateWithLifecycle()
    val isServerRunning = serverState is ProxyServerState.Running
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        SettingsBackTitle(ui = ui)
        SettingsServerPill(
            isServerRunning = isServerRunning,
            port = config.port,
            onToggleServer = {
                if (isServerRunning) viewModel.stopServer()
                else viewModel.startServer()
            },
        )
    }
}
