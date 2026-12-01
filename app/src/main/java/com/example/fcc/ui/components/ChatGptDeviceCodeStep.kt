package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.example.fcc.auth.OpenAiDeviceCodeSession
import com.example.fcc.auth.WebAuthState

@Composable
internal fun ChatGptDeviceCodeStep(
    deviceSession: OpenAiDeviceCodeSession?,
    webAuthState: WebAuthState,
    onRetry: () -> Unit,
    onBackToWeb: () -> Unit,
    onClose: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        DeviceCodeHeader(onBackToWeb = onBackToWeb, onClose = onClose)
        if (deviceSession == null) {
            DeviceCodeLoading()
        } else {
            DeviceCodeCard(deviceSession = deviceSession, clipboard = clipboard, uriHandler = uriHandler)
            if (webAuthState is WebAuthState.Failed) {
                DeviceCodeFailure(message = webAuthState.message, onRetry = onRetry)
            }
        }
    }
}
