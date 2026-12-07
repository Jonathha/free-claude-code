package com.example.fcc.messaging

import com.example.fcc.model.MessagingPlatform

sealed interface BotRuntimeState {
    data object Stopped : BotRuntimeState
    data class Running(val platform: MessagingPlatform, val detail: String) : BotRuntimeState
    data class Error(val platform: MessagingPlatform, val message: String) : BotRuntimeState
}

internal class MessagingConversationHistory {
    private val lock = Any()
    private val sessions = linkedMapOf<String, MutableList<Pair<String, String>>>()

    fun remove(sessionKey: String) {
        synchronized(lock) { sessions.remove(sessionKey) }
    }

    fun begin(sessionKey: String, userText: String): PendingReply = synchronized(lock) {
        val history = sessions.getOrPut(sessionKey) { mutableListOf() }
        history += ("user" to userText)
        if (history.size > 20) history.removeAt(0)
        PendingReply(history.toList()) { reply ->
            synchronized(lock) { history += ("assistant" to reply) }
        }
    }

    internal class PendingReply(
        val messages: List<Pair<String, String>>,
        private val appendReply: (String) -> Unit,
    ) {
        fun complete(reply: String) = appendReply(reply)
    }
}
