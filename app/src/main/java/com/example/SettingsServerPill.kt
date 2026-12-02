package com.example

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.fcc.ui.components.StatusPill
import com.example.fcc.ui.components.StatusTone

@Composable
internal fun SettingsServerPill(
    isServerRunning: Boolean,
    port: Int,
    onToggleServer: () -> Unit,
) {
    StatusPill(
        label = if (isServerRunning) "Proxy :$port" else "Offline",
        tone = if (isServerRunning) StatusTone.SUCCESS else StatusTone.NEUTRAL,
        modifier = Modifier
            .clickable { onToggleServer() }
            .padding(end = 8.dp)
            .testTag("settings_server_pill"),
    )
}
