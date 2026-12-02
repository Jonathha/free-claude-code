package com.example.fcc.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors

@Composable
internal fun SidebarSettingsFooter(statusSubtitle: String, onOpenSettings: () -> Unit) {
    val colors = LocalFccColors.current
    HorizontalDivider(color = colors.line)
    Surface(
        color = colors.panel,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenSettings)
            .testTag("sidebar_settings_button"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SidebarSettingsIcon()
            SidebarSettingsTexts(statusSubtitle = statusSubtitle, modifier = Modifier.weight(1f))
        }
    }
}
