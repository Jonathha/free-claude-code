package com.example.fcc.auth

import kotlinx.serialization.json.JsonObject
import java.util.concurrent.ConcurrentHashMap

internal class DeepSeekWebLocalRun(
    val conversationId: String,
    val messageId: String,
    val userText: String,
    val originalText: String?,
    val originalScope: String?,
    val legacyUnambiguous: Boolean,
) {
    @Volatile var firstRequestStarted = false
    @Volatile var remoteEditConfirmed = false
    @Volatile var remoteEditAttempted = false
    @Volatile var compactionGeneration: String? = null
    val isEdit: Boolean get() = originalScope != null
}

internal object DeepSeekWebLocalRuns {
    private val runs = ConcurrentHashMap<String, DeepSeekWebLocalRun>()

    fun register(scope: String, run: DeepSeekWebLocalRun) {
        runs[scope] = run
    }

    fun unregister(scope: String, run: DeepSeekWebLocalRun) {
        runs.remove(scope, run)
    }

    fun isActive(run: DeepSeekWebLocalRun): Boolean = runs.containsValue(run)

    fun isEditConfirmed(scope: String): Boolean = runs[scope]?.remoteEditConfirmed == true

    fun find(request: JsonObject): DeepSeekWebLocalRun? =
        deepSeekWebConversationScope(request)?.let { runs[it] }
}

internal data class DeepSeekWebMessageLink(
    val chatId: String,
    val modelId: String,
    val accountKey: String,
    val promptHash: String,
    val userTextHash: String,
    val fullPrompt: Boolean,
    val freshCount: Int,
)

internal class DeepSeekWebPendingLink(
    val run: DeepSeekWebLocalRun,
    val fullPrompt: Boolean,
    val freshCount: Int,
    @Volatile var promptHash: String?,
)
