package com.example

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.example.fcc.model.FccConfig
import com.example.fcc.ui.FccViewModel

@Composable
internal fun AppShell(viewModel: FccViewModel, config: FccConfig) {
    val ui = rememberAppUiState(viewModel)
    LaunchedEffect(ui.statusBanner) {
        ui.statusBanner?.let { msg ->
            ui.snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }
    AppLaunchEffects(viewModel)
    AppShellLayout(viewModel, config, ui)
}
