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
    private val settingsPageState: MutableState<AppSettingsPage>,
    private val settingsScrollState: MutableState<Int>,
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
    var settingsPage by settingsPageState
        private set
    var settingsScrollY by settingsScrollState
    var settingsSection by settingsSectionState

    var openIntegratedHistory: (() -> Unit)? = null

    fun openSettings() {
        settingsScrollY = 0
        openSettingsPage(AppSettingsPage.HOME)
    }

    fun openSettingsPage(page: AppSettingsPage) {
        settingsPage = page
        showSettings = true
    }

    fun openProviderPanel() {
        settingsSection = SettingsSection.PROVIDERS
        openSettingsPage(AppSettingsPage.TECHNICAL_DIRECT)
    }

    var embeddedSettings = false

    fun closeSettingsPage() {
        if (embeddedSettings) {
            showSettings = false
            return
        }
        val page = settingsPage.parent
        if (page == null) showSettings = false else settingsPage = page
    }

    fun closeDrawer() {
        scope.launch { drawerState.close() }
    }
}
