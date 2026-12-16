package com.example.fcc.ui.components

internal data class WebConnectHandlers(
    val onStartOpenAiWebLogin: () -> Unit,
    val onHandleOpenAiCallback: (String) -> Unit,
    val onRequestOpenAiDeviceCode: () -> Unit,
    val onDisconnectOpenAi: () -> Unit,
    val onConnectDeepSeekWeb: (String, String) -> Unit,
    val onDisconnectDeepSeekWeb: () -> Unit,
    val onOpenAdvancedProviders: () -> Unit,
    val onDismiss: () -> Unit,
)
