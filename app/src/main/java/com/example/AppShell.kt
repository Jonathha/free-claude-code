package com.example

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.example.fcc.model.FccConfig
import com.example.fcc.ui.FccViewModel
import com.example.fcc.update.OfferReleaseUpdate

@Composable
internal fun AppShell(viewModel: FccViewModel, config: FccConfig) {
    val ui = rememberAppUiState(viewModel)
    val openCode = androidx.compose.ui.platform.LocalContext.current.applicationContext as? OpenCodeEntry
    if (openCode != null) {
        val context = androidx.compose.ui.platform.LocalContext.current
        val history = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
        ) { result ->
            when (result.resultCode) {
                android.app.Activity.RESULT_FIRST_USER -> ui.openSettings()
                android.app.Activity.RESULT_OK -> ui.showQuickModelPicker = true
            }
        }
        LaunchedEffect(openCode) {
            if (openCode.firstLaunch()) {
                history.launch(openCode.destination(context).putExtra("fcc.setup", true))
            }
        }
        androidx.compose.runtime.DisposableEffect(openCode, viewModel, ui, context) {
            ui.openIntegratedHistory = {
                history.launch(openCode.destination(context).putExtra("fcc.history", true))
            }
            val release = openCode.bindHistory(viewModel)
            onDispose {
                ui.openIntegratedHistory = null
                release()
            }
        }
    }
    LaunchedEffect(ui.statusBanner) {
        ui.statusBanner?.let { msg ->
            ui.snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }
    OfferReleaseUpdate(ui.snackbarHostState, viewModel.isChatStreaming)
    AppLaunchEffects(viewModel)
    AppShellLayout(viewModel, config, ui)
}
