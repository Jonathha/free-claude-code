package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.fcc.auth.OpenAiDeviceCodeSession
import com.example.ui.theme.LocalFccColors

@Composable
internal fun DeviceCodeOpenButton(
    deviceSession: OpenAiDeviceCodeSession,
    clipboard: ClipboardManager,
    uriHandler: UriHandler,
) {
    val colors = LocalFccColors.current
    Button(
        onClick = {
            clipboard.setText(AnnotatedString(deviceSession.userCode))
            runCatching { uriHandler.openUri(deviceSession.verificationUrl) }
        },
        colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Icon(Icons.Default.OpenInBrowser, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Copiar código e abrir OpenAI")
    }
}
