package com.example.fcc.ui

internal fun deriveConversationTitle(messages: List<ChatUiMessage>): String {
    val firstUser = messages.firstOrNull { it.role == "user" }
    val raw = firstUser?.text?.trim().orEmpty()
    return when {
        raw.isNotBlank() -> raw.replace("\n", " ").take(42).let {
            if (raw.length > 42) "$it…" else it
        }
        firstUser?.imagePath != null -> "Imagem enviada"
        else -> "Nova conversa"
    }
}
