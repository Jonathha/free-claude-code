package com.example.fcc.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.fcc.auth.OpenAiPkceSession
import com.example.fcc.auth.WebAuthState
import com.example.ui.theme.LocalFccColors

@Composable
internal fun ChatGptWebProxyStep(
    pkceSession: OpenAiPkceSession?,
    webAuthState: WebAuthState,
    onCallbackIntercepted: (String) -> Unit,
    onSwitchToDeviceCode: () -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalFccColors.current
    var pageProgress by remember { mutableStateOf(0) }
    var handledCallback by remember(pkceSession?.state) { mutableStateOf(false) }

    fun maybeHandle(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        if (isLocalAuthCallback(url) && !handledCallback) {
            handledCallback = true
            onCallbackIntercepted(url)
            return true
        }
        return false
    }
    Column(modifier = Modifier.fillMaxSize()) {
        ChatGptWebHeader(
            webAuthState = webAuthState,
            pageProgress = pageProgress,
            onBack = onBack,
            onSwitchToDeviceCode = onSwitchToDeviceCode,
            onClose = onClose,
        )

        if (pkceSession == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accent)
            }
        } else {
            ChatGptWebView(
                authUrl = pkceSession.authUrl,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                onProgress = { pageProgress = it },
                onMaybeHandle = ::maybeHandle,
            )
        }
    }
}
