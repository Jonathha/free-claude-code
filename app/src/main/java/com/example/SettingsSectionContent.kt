package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.fcc.model.FccConfig
import com.example.fcc.ui.FccViewModel

@Composable
internal fun ColumnScope.SettingsSectionContent(
    viewModel: FccViewModel,
    config: FccConfig,
    ui: AppUiState,
) {
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        when (ui.settingsSection) {
            SettingsSection.PROVIDERS -> SettingsProvidersScreen(viewModel, config)
            SettingsSection.MODELS -> SettingsModelsScreen(viewModel, config)
            SettingsSection.MESSAGING -> SettingsMessagingScreen(viewModel, config)
            SettingsSection.SERVER -> SettingsServerScreen(viewModel, config)
            SettingsSection.TERMINAL -> SettingsTerminalScreen(viewModel)
        }
    }
}
