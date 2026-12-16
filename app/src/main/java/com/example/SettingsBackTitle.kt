package com.example

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun SettingsBackTitle(ui: AppUiState) {
    val colors = LocalFccColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = {
                if (ui.settingsPage == AppSettingsPage.TECHNICAL || ui.settingsPage == AppSettingsPage.TECHNICAL_DIRECT) {
                    ui.closeSettingsPage()
                }
            },
            modifier = Modifier
                .size(48.dp)
                .testTag("close_settings_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Voltar",
            )
        }
        Text(
            text = "Painel técnico",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textStrong,
        )
    }
}
