package com.example.fcc.auth

internal data class DeepSeekWebEditTarget(
    val chatId: String,
    val originalText: String,
    val promptHash: String?,
    val fullPrompt: Boolean,
    val freshCount: Int,
)

internal fun deepSeekWebPromptHash(text: String): String =
    DeepSeekWebFingerprint.sha256Hex(text.replace("\r\n", "\n").replace("\r", "\n"))

internal fun DeepSeekWebBridge.resolveEditTarget(
    run: DeepSeekWebLocalRun,
    turns: List<DeepSeekTurn>,
    modelId: String,
    accountKey: String,
): DeepSeekWebEditTarget? {
    val oldText = run.originalText?.takeIf { it.isNotBlank() } ?: return null
    val oldScope = run.originalScope ?: return null
    if (turns.lastOrNull() != ("user" to run.userText)) return null

    val link = messageLinks.find(run)
    if (link != null) {
        if (link.modelId != modelId || link.accountKey != accountKey ||
            link.userTextHash != DeepSeekWebFingerprint.sha256Hex(oldText)) return null
        return DeepSeekWebEditTarget(
            link.chatId, oldText, link.promptHash, link.fullPrompt, link.freshCount,
        )
    }

    // Older installations have only the exact chained history fingerprint.
    // Never use a nearby prefix: that could point at a different message.
    if (!run.legacyUnambiguous) return null
    val originalTurns = turns.dropLast(1) + ("user" to oldText)
    val oldKey = DeepSeekWebFingerprint.chain("[agente-embutido]:$oldScope", originalTurns).last()
    val entry = chatSessions.exact(oldKey, modelId, accountKey) ?: return null
    return DeepSeekWebEditTarget(entry.chatId, oldText, null, false, 0)
}
