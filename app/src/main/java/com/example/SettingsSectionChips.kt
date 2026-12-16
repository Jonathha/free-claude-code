package com.example

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun SettingsSectionChips(ui: AppUiState) {
    val colors = LocalFccColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SettingsSection.entries.forEach { section ->
            val selected = ui.settingsSection == section
            FilterChip(
                selected = selected,
                onClick = { ui.settingsSection = section },
                leadingIcon = {
                    Icon(
                        imageVector = section.icon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                label = { Text(stringResource(section.labelRes)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = colors.accentMuted,
                    selectedLabelColor = colors.accent,
                    selectedLeadingIconColor = colors.accent,
                ),
                modifier = Modifier.testTag(section.testTag),
            )
        }
    }
}
