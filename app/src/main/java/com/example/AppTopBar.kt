package com.example

import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fcc.model.FccConfig
import com.example.fcc.ui.FccViewModel
import com.example.fcc.ui.components.ConnectInitialTarget
import com.example.ui.theme.LocalFccColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppTopBar(config: FccConfig, viewModel: FccViewModel, ui: AppUiState) {
    val colors = LocalFccColors.current
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val (accountLabel, accountTone) = accountLabelAndTone(config)
    CenterAlignedTopAppBar(
        navigationIcon = { AppTopBarNavigation(ui) },
        title = {},
        actions = {
            AppTopBarActions(
                hasMessages = chatMessages.isNotEmpty(),
                accountLabel = accountLabel,
                accountTone = accountTone,
                onNewChat = viewModel::startNewChat,
                onOpenConnect = { ui.connectTarget = ConnectInitialTarget.CHOOSE },
                onOpenDeepSeekInspector = { ui.showDeepSeekLiveInspector = true },
                onOpenDiagnostics = { ui.showDiagnostics = true },
            )
        },
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = colors.bg),
    )
}
