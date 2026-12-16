package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.fcc.model.FccConfig
import com.example.fcc.ui.FccViewModel
import com.example.ui.theme.LocalFccColors

@Composable
internal fun SettingsOverlayHeader(viewModel: FccViewModel, config: FccConfig, ui: AppUiState) {
    val colors = LocalFccColors.current
    Surface(
        color = colors.panel,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            SettingsHeaderBar(viewModel = viewModel, config = config, ui = ui)
            SettingsSectionChips(ui = ui)
            HorizontalDivider(color = colors.line)
        }
    }
}
