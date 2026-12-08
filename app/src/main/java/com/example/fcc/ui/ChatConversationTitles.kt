package com.example.fcc.ui

import com.example.fcc.agent.MAX_CONVERSATION_TITLE_LENGTH

internal fun deriveConversationTitle(messages: List<ChatUiMessage>): String {
    val firstUser = messages.firstOrNull { it.role == "user" }
    val raw = firstUser?.text?.trim().orEmpty()
    return when {
        raw.isNotBlank() -> raw.replace(Regex("\\s+"), " ").filterNot { it.isISOControl() }.trim().let { clean ->
            if (clean.isBlank()) "Nova conversa"
            else if (clean.length <= MAX_CONVERSATION_TITLE_LENGTH) clean
            else clean.take(MAX_CONVERSATION_TITLE_LENGTH - 1).let { prefix ->
                (if (prefix.lastOrNull()?.isHighSurrogate() == true) prefix.dropLast(1) else prefix).trimEnd() + "…"
            }
        }
        firstUser?.imagePath != null -> "Imagem enviada"
        else -> "Nova conversa"
    }
}
