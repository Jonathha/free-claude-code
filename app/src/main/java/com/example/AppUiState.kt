package com.example

import androidx.compose.material3.DrawerState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.SoftwareKeyboardController
import com.example.fcc.agent.PreviewArtifactRecord
import com.example.fcc.ui.components.ConnectInitialTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal class AppUiState(
    val scope: CoroutineScope,
    val drawerState: DrawerState,
    val snackbarHostState: SnackbarHostState,
    private val showSettingsState: MutableState<Boolean>,
    private val settingsSectionState: MutableState<SettingsSection>,
) {
    var statusBanner: String? = null
    var keyboardController: SoftwareKeyboardController? = null
    var showQuickModelPicker by mutableStateOf(false)
    var showDeepSeekLiveInspector by mutableStateOf(false)
    var showDiagnostics by mutableStateOf(false)
    var showConversationSearch by mutableStateOf(false)
    var connectTarget by mutableStateOf<ConnectInitialTarget?>(null)
    var previewArtifact by mutableStateOf<PreviewArtifactRecord?>(null)
    var showSettings by showSettingsState
    var settingsSection by settingsSectionState

    fun closeDrawer() {
        scope.launch { drawerState.close() }
    }
}
