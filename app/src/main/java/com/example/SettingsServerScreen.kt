package com.example

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fcc.model.FccConfig
import com.example.fcc.ui.FccViewModel
import com.example.fcc.ui.screens.ServerScreen

@Composable
internal fun SettingsServerScreen(viewModel: FccViewModel, config: FccConfig) {
    val serverState by viewModel.serverState.collectAsStateWithLifecycle()
    val shizukuStatus by viewModel.shizukuStatus.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    ServerScreen(
        config = config,
        serverState = serverState,
        shizukuStatus = shizukuStatus,
        logs = logs,
        onStartServer = viewModel::startServer,
        onStopServer = viewModel::stopServer,
        onRestartServer = viewModel::restartServer,
        onRefreshShizuku = viewModel::refreshShizuku,
        onRequestShizukuPermission = viewModel::requestShizukuPermission,
        onOpenShizukuApp = { viewModel.openShizukuApp() },
        onClearLogs = viewModel::clearLogs,
        onThemeChange = viewModel::setThemeMode,
    )
}
