package com.example

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fcc.model.FccConfig
import com.example.fcc.ui.FccViewModel
import com.example.fcc.ui.components.ClaudeModelPickerDialog
import com.example.fcc.ui.components.PreviewSheetDialog
import com.example.fcc.ui.components.WebConnectDialog
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@Composable
internal fun AppDialogs(viewModel: FccViewModel, config: FccConfig, ui: AppUiState) {
    val webAuthState by viewModel.webAuthState.collectAsStateWithLifecycle()
    val openAiPkceSession by viewModel.openAiPkceSession.collectAsStateWithLifecycle()
    val openAiDeviceSession by viewModel.openAiDeviceSession.collectAsStateWithLifecycle()
    if (ui.showQuickModelPicker) {
        val ime = WindowInsets.ime
        val density = LocalDensity.current
        val focusManager = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        var ready by remember { mutableStateOf(ime.getBottom(density) == 0) }
        BackHandler(enabled = !ready) { ui.showQuickModelPicker = false }
        LaunchedEffect(ime, density) {
            if (!ready) {
                // The empty-chat chip can also open the picker while the composer is focused.
                focusManager.clearFocus()
                keyboard?.hide()
                // This is only for opening; the picker can subsequently open its own keyboard.
                withTimeoutOrNull(600L) { snapshotFlow { ime.getBottom(density) }.first { it == 0 } }
                ready = true
            }
        }
        if (ready) ClaudeModelPickerDialog(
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
            onOpenAdvancedProviders = ui::openProviderPanel,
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
