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
    val previousUserMessageId: String? = null,
    val previousUnconfirmedDeepSeek: Boolean = false,
    val memoryEpoch: Long? = null,
    val previousUserText: String? = null,
    val previousAnswerText: String? = null,
) {
    @Volatile var firstRequestStarted = false
    @Volatile var remoteEditConfirmed = false
    @Volatile var remoteEditAttempted = false
    @Volatile var compactionGeneration: String? = null
    @Volatile var unconfirmedSubmission = false
    @Volatile var confirmedRequestKey: String? = null
    @Volatile var confirmedSystemKey: String? = null
    @Volatile var confirmedChatId: String? = null
    @Volatile var confirmedModelId: String? = null
    @Volatile var confirmedAccountKey: String? = null
    @Volatile var authorizedCompactionGeneration: String? = null
    @Volatile var completedHistoryWriter: ((List<JsonObject>) -> Unit)? = null
    val isEdit: Boolean get() = originalScope != null
}

internal const val DEEPSEEK_UNCONFIRMED_SESSION_PREFIX = "Continuidade do DeepSeek Web não confirmada."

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
