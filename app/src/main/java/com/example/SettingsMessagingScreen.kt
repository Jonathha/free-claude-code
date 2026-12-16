package com.example

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fcc.model.FccConfig
import com.example.fcc.ui.FccViewModel
import com.example.fcc.ui.screens.MessagingScreen
import com.example.fcc.ui.screens.TerminalScreen

@Composable
internal fun SettingsMessagingScreen(viewModel: FccViewModel, config: FccConfig) {
    val botState by viewModel.botState.collectAsStateWithLifecycle()
    MessagingScreen(
        config = config,
        botState = botState,
        onSaveMessaging = viewModel::updateMessagingConfig,
        onStartBot = viewModel::startMessagingBot,
        onStopBot = viewModel::stopMessagingBot,
    )
}

@Composable
internal fun SettingsTerminalScreen(viewModel: FccViewModel) {
    val sessions by viewModel.terminalSessions.collectAsStateWithLifecycle()
    val activeSessionId by viewModel.activeTerminalSessionId.collectAsStateWithLifecycle()
    TerminalScreen(
        sessions = sessions,
        activeSessionId = activeSessionId,
        onSelectSession = viewModel::selectTerminalSession,
        onNewSession = viewModel::newTerminalSession,
        onCloseSession = viewModel::closeTerminalSession,
        onClearSession = viewModel::clearTerminal,
        onSubmitCommand = viewModel::submitTerminalCommand,
    )
}
