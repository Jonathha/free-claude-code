package com.example.fcc.ui.components

import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.fcc.FccRuntime
import com.example.fcc.auth.attachVerificationHost
import com.example.fcc.auth.detachVerificationHost

@Composable
internal fun DeepSeekSessionWebView(modifier: Modifier) {
    val context = LocalContext.current
    val bridge = remember(context) { FccRuntime.get(context).deepSeekWebBridge }
    var unavailable by remember { mutableStateOf(false) }
    Box(modifier) {
        AndroidView(
            factory = { ctx ->
                FrameLayout(ctx).also { host ->
                    unavailable = !bridge.attachVerificationHost(host) { unavailable = true }
                }
            },
            onReset = null,
            onRelease = { host -> bridge.detachVerificationHost(host) },
            modifier = Modifier.fillMaxSize(),
        )
        if (unavailable) {
            Text(
                text = "A página original do DeepSeek não está disponível ou está em uso. Volte à conversa ou conecte a conta novamente.",
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                textAlign = TextAlign.Center,
            )
        }
    }
}
