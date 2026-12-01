package com.example.fcc.ui.screens

fun formatModelFriendly(modelRef: String): String {
    val provider = modelRef.substringBefore('/', "")
    val model = modelRef.substringAfter('/')
    val providerLabel = when (provider) {
        "openai" -> "ChatGPT"
        "gemini" -> "Gemini"
        "nvidia_nim" -> "NIM"
        "groq" -> "Groq"
        "open_router", "openrouter" -> "OpenRouter"
        else -> provider.replaceFirstChar { it.uppercase() }
    }
    return if (providerLabel.isBlank()) model else "$providerLabel • $model"
}
