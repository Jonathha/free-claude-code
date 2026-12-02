package com.example

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.fcc.model.FccConfig
import com.example.fcc.ui.FccViewModel
import com.example.ui.theme.LocalFccColors

@Composable
internal fun SettingsOverlay(viewModel: FccViewModel, config: FccConfig, ui: AppUiState) {
    val colors = LocalFccColors.current
    AnimatedVisibility(
        visible = ui.showSettings,
        enter = fadeIn() + slideInVertically { it / 12 },
        exit = fadeOut() + slideOutVertically { it / 12 },
    ) {
        BackHandler(enabled = ui.showSettings) {
            ui.showSettings = false
        }
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .testTag("settings_overlay"),
            color = colors.bg,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                SettingsOverlayHeader(viewModel = viewModel, config = config, ui = ui)
                SettingsSectionContent(viewModel = viewModel, config = config, ui = ui)
            }
        }
    }
}
