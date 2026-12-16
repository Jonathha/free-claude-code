package com.example.fcc.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.fcc.auth.OpenAiDeviceCodeSession
import com.example.fcc.auth.OpenAiPkceSession
import com.example.fcc.auth.WebAuthState
import com.example.fcc.model.FccConfig

@Composable
fun WebConnectDialog(
    initialTarget: ConnectInitialTarget,
    config: FccConfig,
    webAuthState: WebAuthState,
    openAiPkceSession: OpenAiPkceSession?,
    openAiDeviceSession: OpenAiDeviceCodeSession?,
    onStartOpenAiWebLogin: () -> Unit,
    onHandleOpenAiCallback: (String) -> Unit,
    onRequestOpenAiDeviceCode: () -> Unit,
    onDisconnectOpenAi: () -> Unit,
    onConnectDeepSeekWeb: (String, String) -> Unit,
    onDisconnectDeepSeekWeb: () -> Unit,
    onOpenAdvancedProviders: () -> Unit,
    onDismiss: () -> Unit,
) {
    var step by remember(initialTarget) { mutableStateOf(initialConnectStep(initialTarget)) }
    LaunchedEffect(initialTarget) {
        if (initialTarget == ConnectInitialTarget.CHATGPT && openAiPkceSession == null) {
            onStartOpenAiWebLogin()
        }
    }
    LaunchedEffect(webAuthState) {
        if (webAuthState is WebAuthState.Connected) {
            onDismiss()
        }
    }
    WebConnectDialogFrame(
        isFullWeb = step == ConnectStep.CHATGPT_WEB || step == ConnectStep.DEEPSEEK_WEB,
        onDismiss = onDismiss,
    ) {
        WebConnectStepRouter(
            step = step,
            onSelectStep = { step = it },
            config = config,
            webAuthState = webAuthState,
            pkceSession = openAiPkceSession,
            deviceSession = openAiDeviceSession,
            handlers = WebConnectHandlers(
                onStartOpenAiWebLogin = onStartOpenAiWebLogin,
                onHandleOpenAiCallback = onHandleOpenAiCallback,
                onRequestOpenAiDeviceCode = onRequestOpenAiDeviceCode,
                onDisconnectOpenAi = onDisconnectOpenAi,
                onConnectDeepSeekWeb = onConnectDeepSeekWeb,
                onDisconnectDeepSeekWeb = onDisconnectDeepSeekWeb,
                onOpenAdvancedProviders = onOpenAdvancedProviders,
                onDismiss = onDismiss,
            ),
        )
    }
}
