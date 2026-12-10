package com.example.fcc.ui

import com.example.fcc.agent.MAX_CONVERSATION_TITLE_LENGTH
import com.example.fcc.config.ChatConversationRecord

internal fun deriveConversationTitle(messages: List<ChatUiMessage>): String {
    val firstUser = messages.firstOrNull { it.role == "user" }
    return deriveConversationTitle(firstUser?.text, firstUser?.imagePath != null)
}

private fun deriveConversationTitle(text: String?, hasImage: Boolean): String {
    val raw = text?.trim().orEmpty()
    return when {
        raw.isNotBlank() -> raw.replace(Regex("\\s+"), " ").filterNot { it.isISOControl() }.trim().let { clean ->
            if (clean.isBlank()) "Nova conversa"
            else if (clean.length <= MAX_CONVERSATION_TITLE_LENGTH) clean
            else clean.take(MAX_CONVERSATION_TITLE_LENGTH - 1).let { prefix ->
                (if (prefix.lastOrNull()?.isHighSurrogate() == true) prefix.dropLast(1) else prefix).trimEnd() + "…"
            }
        }
        hasImage -> "Imagem enviada"
        else -> "Nova conversa"
    }
}

// Older records have no persisted state; recover only titles matching the original fallback.
internal fun ChatConversationRecord.isTitlePersonalizationPending(): Boolean {
    if (hasCustomTitle) return false
    titlePersonalizationPending?.let { return it }
    val firstUser = messages.firstOrNull { it.role == "user" }
    return title == deriveConversationTitle(firstUser?.text, firstUser?.imagePath != null)
}
