package com.example.fcc.ui.components

import androidx.compose.runtime.Composable
import com.example.fcc.auth.OpenAiDeviceCodeSession
import com.example.fcc.auth.OpenAiPkceSession
import com.example.fcc.auth.WebAuthState
import com.example.fcc.model.FccConfig

@Composable
internal fun WebConnectStepRouter(
    step: ConnectStep,
    onSelectStep: (ConnectStep) -> Unit,
    config: FccConfig,
    webAuthState: WebAuthState,
    pkceSession: OpenAiPkceSession?,
    deviceSession: OpenAiDeviceCodeSession?,
    handlers: WebConnectHandlers,
) {
    when (step) {
        ConnectStep.CHOOSE -> ChooseAccountContent(
            config = config,
            onChooseChatGpt = {
                handlers.onStartOpenAiWebLogin()
                onSelectStep(ConnectStep.CHATGPT_WEB)
            },
            onChooseGemini = { onSelectStep(ConnectStep.GEMINI_WEB) },
            onDisconnectChatGpt = handlers.onDisconnectOpenAi,
            onOpenAdvancedProviders = {
                handlers.onDismiss()
                handlers.onOpenAdvancedProviders()
            },
            onClose = handlers.onDismiss,
        )
        ConnectStep.CHATGPT_WEB -> ChatGptWebProxyStep(
            pkceSession = pkceSession,
            webAuthState = webAuthState,
            onCallbackIntercepted = handlers.onHandleOpenAiCallback,
            onSwitchToDeviceCode = {
                handlers.onRequestOpenAiDeviceCode()
                onSelectStep(ConnectStep.CHATGPT_DEVICE)
            },
            onBack = { onSelectStep(ConnectStep.CHOOSE) },
            onClose = handlers.onDismiss,
        )
        ConnectStep.CHATGPT_DEVICE -> ChatGptDeviceCodeStep(
            deviceSession = deviceSession,
            webAuthState = webAuthState,
            onRetry = handlers.onRequestOpenAiDeviceCode,
            onBackToWeb = {
                handlers.onStartOpenAiWebLogin()
                onSelectStep(ConnectStep.CHATGPT_WEB)
            },
            onClose = handlers.onDismiss,
        )
        ConnectStep.GEMINI_WEB -> GeminiWebProxyStep(
            webAuthState = webAuthState,
            onConnectKey = handlers.onConnectGeminiKey,
            onBack = { onSelectStep(ConnectStep.CHOOSE) },
            onClose = handlers.onDismiss,
        )
    }
}
