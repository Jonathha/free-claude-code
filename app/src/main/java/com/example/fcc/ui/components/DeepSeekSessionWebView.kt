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
import com.example.fcc.auth.DeepSeekChatLocation
import com.example.fcc.auth.attachInspectorHost
import com.example.fcc.auth.attachVerificationHost
import com.example.fcc.auth.detachVisibleHost
import com.example.fcc.auth.reloadInspectorHost

@Composable
internal fun DeepSeekSessionWebView(
    modifier: Modifier,
    inspector: Boolean = false,
    reloadRequest: Int = 0,
    expectedChat: DeepSeekChatLocation? = null,
) {
    val context = LocalContext.current
    val bridge = remember(context) { FccRuntime.get(context).deepSeekWebBridge }
    var unavailable by remember { mutableStateOf(false) }
    Box(modifier) {
        AndroidView(
            factory = { ctx ->
                FrameLayout(ctx).also { host ->
                    val onUnavailable = { unavailable = true }
                    unavailable = if (inspector) !bridge.attachInspectorHost(host, onUnavailable)
                    else !bridge.attachVerificationHost(host, onUnavailable, expectedChat)
                    host.tag = reloadRequest
                }
            },
            update = { host ->
                if (inspector && host.tag != reloadRequest) {
                    host.tag = reloadRequest
                    unavailable = if (bridge.visibleHost === host) !bridge.reloadInspectorHost(host)
                    else !bridge.attachInspectorHost(host) { unavailable = true }
                }
            },
            onReset = null,
            onRelease = { host -> bridge.detachVisibleHost(host) },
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
