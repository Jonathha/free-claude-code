package com.example

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fcc.model.FccConfig
import com.example.fcc.ui.FccViewModel
import com.example.fcc.ui.components.ClaudeModelPickerDialog
import com.example.fcc.ui.components.PreviewSheetDialog
import com.example.fcc.ui.components.WebConnectDialog
import kotlinx.coroutines.launch

@Composable
internal fun AppDialogs(viewModel: FccViewModel, config: FccConfig, ui: AppUiState) {
    val webAuthState by viewModel.webAuthState.collectAsStateWithLifecycle()
    val openAiPkceSession by viewModel.openAiPkceSession.collectAsStateWithLifecycle()
    val openAiDeviceSession by viewModel.openAiDeviceSession.collectAsStateWithLifecycle()
    if (ui.showQuickModelPicker) {
        ClaudeModelPickerDialog(
            config = config,
            onDismiss = { ui.showQuickModelPicker = false },
            onSelect = viewModel::quickSelectModelAndEffort,
        )
    }
    if (ui.showDeepSeekLiveInspector) {
        com.example.fcc.ui.components.DeepSeekLiveInspectorDialog(
            onDismiss = { ui.showDeepSeekLiveInspector = false },
        )
    }
    if (ui.showDiagnostics) {
        com.example.fcc.ui.components.DiagnosticLogsDialog { ui.showDiagnostics = false }
    }
    ui.connectTarget?.let { target ->
        WebConnectDialog(
            initialTarget = target,
            config = config,
            webAuthState = webAuthState,
            openAiPkceSession = openAiPkceSession,
            openAiDeviceSession = openAiDeviceSession,
            onStartOpenAiWebLogin = viewModel::startOpenAiWebLogin,
            onHandleOpenAiCallback = viewModel::handleOpenAiCallbackUrl,
            onRequestOpenAiDeviceCode = viewModel::requestOpenAiDeviceCode,
            onDisconnectOpenAi = viewModel::disconnectOpenAi,
            onConnectDeepSeekWeb = viewModel::connectDeepSeekWeb,
            onDisconnectDeepSeekWeb = viewModel::disconnectDeepSeekWeb,
            onOpenAdvancedProviders = {
                ui.settingsSection = SettingsSection.PROVIDERS
                ui.showSettings = true
            },
            onDismiss = {
                viewModel.resetWebAuth()
                ui.connectTarget = null
            },
        )
    }
    ui.previewArtifact?.let { artifact ->
        PreviewSheetDialog(
            artifact = artifact,
            onDismiss = { ui.previewArtifact = null },
            onActionMessage = { msg ->
                ui.scope.launch { ui.snackbarHostState.showSnackbar(msg) }
            },
        )
    }
}
