package com.example

import com.example.fcc.model.FccConfig
import com.example.fcc.ui.components.StatusTone

internal fun accountLabelAndTone(config: FccConfig): Pair<String, StatusTone> {
    val chatGptConnected = config.openaiAccessToken.isNotBlank()
    val deepSeekWebConnected = config.deepseekWebToken.isNotBlank()
    val geminiConnected = config.apiKeysFor("gemini").isNotEmpty()
    return when {
        config.model.startsWith("openai/") && chatGptConnected -> "ChatGPT" to StatusTone.SUCCESS
        config.model.startsWith("deepseek_web/") && deepSeekWebConnected -> "DeepSeek" to StatusTone.INFO
        config.model.startsWith("gemini/") && geminiConnected -> "Gemini" to StatusTone.INFO
        chatGptConnected -> "ChatGPT" to StatusTone.SUCCESS
        deepSeekWebConnected -> "DeepSeek" to StatusTone.INFO
        geminiConnected -> "Gemini" to StatusTone.INFO
        else -> "Conectar" to StatusTone.WARN
    }
}

internal fun sidebarStatusSubtitle(config: FccConfig, isServerRunning: Boolean): String {
    val (accountLabel, _) = accountLabelAndTone(config)
    val chatGptConnected = config.openaiAccessToken.isNotBlank()
    val deepSeekWebConnected = config.deepseekWebToken.isNotBlank()
    val geminiConnected = config.apiKeysFor("gemini").isNotEmpty()
    val anyQuickConnected = chatGptConnected || deepSeekWebConnected || geminiConnected
    return when {
        isServerRunning && anyQuickConnected ->
            "$accountLabel • Proxy :${config.port}"
        isServerRunning -> "Proxy ativo (:${config.port})"
        anyQuickConnected -> "$accountLabel conectado"
        else -> "Provedores, modelos e servidor"
    }
}
