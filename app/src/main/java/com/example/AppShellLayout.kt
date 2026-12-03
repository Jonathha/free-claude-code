package com.example

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.runtime.Composable
import com.example.fcc.model.FccConfig
import com.example.fcc.ui.FccViewModel
import com.example.ui.theme.LocalFccColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppShellLayout(viewModel: FccViewModel, config: FccConfig, ui: AppUiState) {
    val colors = LocalFccColors.current
    BackHandler(enabled = ui.drawerState.isOpen) {
        ui.closeDrawer()
    }
    ModalNavigationDrawer(
        drawerState = ui.drawerState,
        gesturesEnabled = !ui.showSettings,
        drawerContent = {
            AppSidebar(config = config, viewModel = viewModel, ui = ui)
        },
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout),
            containerColor = colors.bg,
            snackbarHost = { SnackbarHost(ui.snackbarHostState) },
            topBar = {
                AppTopBar(config = config, viewModel = viewModel, ui = ui)
            },
        ) { innerPadding ->
            ChatPane(
                viewModel = viewModel,
                config = config,
                ui = ui,
                innerPadding = innerPadding,
            )
        }
    }
    ConversationSearchOverlay(viewModel = viewModel, ui = ui)
    SettingsOverlay(viewModel = viewModel, config = config, ui = ui)
    AppDialogs(viewModel = viewModel, config = config, ui = ui)
}
