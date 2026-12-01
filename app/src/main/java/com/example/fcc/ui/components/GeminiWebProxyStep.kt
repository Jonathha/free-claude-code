package com.example.fcc.ui.components

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import com.example.fcc.auth.WebAuthState

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun GeminiWebProxyStep(
    webAuthState: WebAuthState,
    onConnectKey: (String) -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var apiKeyInput by remember { mutableStateOf("") }
    var pageProgress by remember { mutableStateOf(0) }
    val isBusy = webAuthState is WebAuthState.InProgress

    Column(modifier = Modifier.fillMaxSize()) {
        GeminiWebHeader(
            pageProgress = pageProgress,
            isBusy = isBusy,
            onBack = onBack,
            onClose = onClose,
        )
        GeminiWebView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            onProgress = { pageProgress = it },
        )
        GeminiConnectBar(
            webAuthState = webAuthState,
            apiKeyInput = apiKeyInput,
            isBusy = isBusy,
            onKeyChange = { apiKeyInput = it },
            clipboard = clipboard,
            onConnectKey = onConnectKey,
        )
    }
}
