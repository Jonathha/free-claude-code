package com.example

import androidx.compose.material3.DrawerValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fcc.ui.FccViewModel

@Composable
internal fun rememberAppUiState(viewModel: FccViewModel): AppUiState {
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val showSettings = rememberSaveable { mutableStateOf(false) }
    val settingsPage = rememberSaveable { mutableStateOf(AppSettingsPage.HOME) }
    val settingsScrollY = rememberSaveable { mutableStateOf(0) }
    val settingsSection = rememberSaveable { mutableStateOf(SettingsSection.PROVIDERS) }
    val state = remember(scope, drawerState, snackbarHostState) {
        AppUiState(scope, drawerState, snackbarHostState, showSettings, settingsPage, settingsScrollY, settingsSection)
    }
    state.statusBanner = statusBanner
    state.keyboardController = keyboardController
    return state
}
