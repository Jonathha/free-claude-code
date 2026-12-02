package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.fcc.auth.WebAuthState

@Composable
internal fun DeepSeekWebProxyStep(
    existingToken: String,
    webAuthState: WebAuthState,
    onSessionReady: (String, String) -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
) {
    var pageProgress by remember { mutableStateOf(0) }
    val isBusy = webAuthState is WebAuthState.InProgress

    Column(modifier = Modifier.fillMaxSize()) {
        DeepSeekWebHeader(
            webAuthState = webAuthState,
            pageProgress = pageProgress,
            isBusy = isBusy,
            onBack = onBack,
            onClose = onClose,
        )
        DeepSeekWebView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            existingToken = existingToken,
            onProgress = { pageProgress = it },
            onSessionReady = onSessionReady,
        )
    }
}
