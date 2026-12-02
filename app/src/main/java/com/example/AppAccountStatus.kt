package com.example

import com.example.fcc.model.FccConfig
import com.example.fcc.ui.components.StatusTone

internal fun accountLabelAndTone(config: FccConfig): Pair<String, StatusTone> {
    val chatGptConnected = config.openaiAccessToken.isNotBlank()
    val geminiConnected = config.apiKeysFor("gemini").isNotEmpty()
    return when {
        config.model.startsWith("openai/") && chatGptConnected -> "ChatGPT" to StatusTone.SUCCESS
        config.model.startsWith("gemini/") && geminiConnected -> "Gemini" to StatusTone.INFO
        chatGptConnected -> "ChatGPT" to StatusTone.SUCCESS
        geminiConnected -> "Gemini" to StatusTone.INFO
        else -> "Conectar" to StatusTone.WARN
    }
}

internal fun sidebarStatusSubtitle(config: FccConfig, isServerRunning: Boolean): String {
    val (accountLabel, _) = accountLabelAndTone(config)
    val chatGptConnected = config.openaiAccessToken.isNotBlank()
    val geminiConnected = config.apiKeysFor("gemini").isNotEmpty()
    return when {
        isServerRunning && (chatGptConnected || geminiConnected) ->
            "$accountLabel • Proxy :${config.port}"
        isServerRunning -> "Proxy ativo (:${config.port})"
        chatGptConnected || geminiConnected -> "$accountLabel conectado"
        else -> "Provedores, modelos e servidor"
    }
}
