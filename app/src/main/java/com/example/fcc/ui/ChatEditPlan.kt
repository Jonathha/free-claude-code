package com.example.fcc.ui

internal data class PendingChatEdit(
    val conversationId: String,
    val assistantId: String,
    val originalMessages: List<ChatUiMessage>,
)

internal data class ChatEditPlan(
    val prefix: List<ChatUiMessage>,
    val user: ChatUiMessage,
)

internal fun buildChatEditPlan(
    messages: List<ChatUiMessage>,
    messageId: String,
    rawText: String,
    scope: String,
): ChatEditPlan? {
    val index = messages.indexOfFirst { it.id == messageId && it.role == "user" }
    if (index < 0) return null
    val original = messages[index]
    val text = rawText.trim()
    if (text.isEmpty() && original.imagePath.isNullOrBlank()) return null
    return ChatEditPlan(
        prefix = messages.take(index),
        user = original.copy(text = text, editScope = scope),
    )
}

internal fun editBranchScope(prefix: List<ChatUiMessage>, user: ChatUiMessage): String? =
    user.editScope ?: prefix.lastOrNull { it.editScope != null }?.editScope
