package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.unit.dp
import com.example.fcc.auth.OpenAiDeviceCodeSession
import com.example.ui.theme.LocalFccColors

@Composable
internal fun DeviceCodeCard(
    deviceSession: OpenAiDeviceCodeSession,
    clipboard: ClipboardManager,
    uriHandler: UriHandler,
) {
    val colors = LocalFccColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.panel,
        border = BorderStroke(1.dp, colors.lineStrong),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "1. Copie o código abaixo e abra a página da OpenAI:",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.muted,
            )
            DeviceCodeChip(userCode = deviceSession.userCode, clipboard = clipboard)
            DeviceCodeOpenButton(deviceSession = deviceSession, clipboard = clipboard, uriHandler = uriHandler)
            DeviceCodeWaiting()
        }
    }
}
