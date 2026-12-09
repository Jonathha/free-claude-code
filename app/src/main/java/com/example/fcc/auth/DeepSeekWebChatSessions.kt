package com.example.fcc.auth

import java.security.MessageDigest

internal typealias DeepSeekTurn = Pair<String, String>

internal data class DeepSeekWebPendingTurn(
    val key: String,
    val modelId: String,
    val accountKey: String,
    val messageLink: DeepSeekWebPendingLink? = null,
    val investigationSeen: Boolean = false,
    val customizationApplied: Boolean = false,
    val effortGuideSeen: Boolean = false,
    val localRun: DeepSeekWebLocalRun? = null,
    val systemKey: String? = null,
    val expectedChatId: String? = null,
    val promptHash: String? = null,
    val instructionHashes: Map<String, String> = emptyMap(),
    val scope: String? = null,
)

internal object DeepSeekWebFingerprint {
    fun sha256Hex(text: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    /**
     * Hash encadeado: índice i = hash do system + os i primeiros turnos.
     * Tamanho da lista = turns.size + 1.
     */
    fun chain(system: String, turns: List<DeepSeekTurn>): List<String> {
        val out = ArrayList<String>(turns.size + 1)
        var h = sha256Hex("sys:${system.length}:$system")
        out += h
        for ((role, text) in turns) {
            h = sha256Hex("$h|$role|${text.length}:$text")
            out += h
        }
        return out
    }
}

private val DEEPSEEK_CHAT_ID_REGEX = Regex("""/a/chat/s/([^/?#\s]+)""")

internal fun deepSeekChatIdFromUrl(url: String?): String? =
    url?.let { DEEPSEEK_CHAT_ID_REGEX.find(it)?.groupValues?.get(1) }

internal fun deepSeekChatUrl(baseUrl: String, chatId: String): String =
    baseUrl.trimEnd('/') + "/a/chat/s/" + chatId

/**
 * Lembra qual chat do DeepSeek Web corresponde a cada conversa já enviada.
 * A associação é persistida no aparelho e a consulta não a consome, permitindo
 * retomar o mesmo chat após a recriação do aplicativo ou uma falha de rede.
 */
internal class DeepSeekWebChatSessions(
    private val maxEntries: Int = 2048,
    private val disk: DeepSeekWebSessionDisk? = null,
) {

    data class Entry(
        val chatId: String, val modelId: String, val accountKey: String,
        val investigationSeen: Boolean = false, val customizationApplied: Boolean = false,
        val effortGuideSeen: Boolean = false,
        val instructionHashes: Map<String, String> = emptyMap(),
        val systemKey: String? = null,
        val confirmedKey: String? = null,
    )

    data class Continuation(
        val chatId: String, val newTurns: List<DeepSeekTurn>,
        val investigationSeen: Boolean = false, val customizationApplied: Boolean = false,
        val effortGuideSeen: Boolean = false,
        val instructionHashes: Map<String, String> = emptyMap(),
        val matchedKey: String? = null,
    )

    private val entries: LinkedHashMap<String, Entry> by lazy {
        object : LinkedHashMap<String, Entry>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, DeepSeekWebChatSessions.Entry>?): Boolean =
                size > maxEntries
        }.apply {
            disk?.load(maxEntries)?.forEach { (key, entry) -> put(key, entry) }
        }
    }

    /**
     * [hashes] vem de [DeepSeekWebFingerprint.chain] para [turns].
     * Procura o maior prefixo do histórico que seja exatamente uma requisição já concluída.
     * Devolve só os turnos que o DeepSeek ainda não viu, ou null se não for continuação segura.
     */
    @Synchronized
    fun find(
        hashes: List<String>,
        turns: List<DeepSeekTurn>,
        modelId: String,
        accountKey: String,
    ): Continuation? = lookup(hashes, turns, modelId, accountKey, consume = false)

    @Synchronized
    fun take(
        hashes: List<String>,
        turns: List<DeepSeekTurn>,
        modelId: String,
        accountKey: String,
    ): Continuation? = lookup(hashes, turns, modelId, accountKey, consume = true)

    private fun lookup(
        hashes: List<String>,
        turns: List<DeepSeekTurn>,
        modelId: String,
        accountKey: String,
        consume: Boolean,
    ): Continuation? {
        if (turns.size < 2 || hashes.size != turns.size + 1) return null
        if (turns.last().first != "user") return null
        for (k in turns.size - 1 downTo 1) {
            val entry = entries[hashes[k]] ?: continue
            if (entry.modelId != modelId || entry.accountKey != accountKey) return null
            val start = if (turns[k].first == "assistant") k + 1 else k
            val fresh = turns.subList(start, turns.size)
            if (fresh.isEmpty()) return null
            if (consume) {
                entries.remove(hashes[k])
                disk?.save(entries)
            }
            return Continuation(entry.chatId, fresh.toList(), entry.investigationSeen, entry.customizationApplied, entry.effortGuideSeen, entry.instructionHashes, hashes[k])
        }
        return null
    }

    @Synchronized
    fun exact(key: String, modelId: String, accountKey: String): Entry? =
        entries[key]?.takeIf { it.modelId == modelId && it.accountKey == accountKey }

    @Synchronized
    fun put(key: String, entry: Entry): Boolean {
        entries[key] = entry
        return disk?.save(entries) ?: true
    }

    private fun scopeKey(scope: String, modelId: String, accountKey: String): String =
        DeepSeekWebFingerprint.sha256Hex("fcc-confirmed-scope:$scope:$modelId:$accountKey")

    @Synchronized
    fun latest(scope: String, modelId: String, accountKey: String): Entry? =
        exact(scopeKey(scope, modelId, accountKey), modelId, accountKey)

    /** The scope receipt can outlive its duplicate prefix entry in the bounded cache. */
    fun fromConfirmed(entry: Entry, hashes: List<String>, turns: List<DeepSeekTurn>): Continuation? {
        val key = entry.confirmedKey ?: return null
        if (turns.size < 2 || hashes.size != turns.size + 1 || turns.last().first != "user") return null
        val k = hashes.indexOf(key)
        if (k !in 1 until turns.size) return null
        val start = if (turns[k].first == "assistant") k + 1 else k
        if (start >= turns.size) return null
        return Continuation(entry.chatId, turns.subList(start, turns.size).toList(), entry.investigationSeen,
            entry.customizationApplied, entry.effortGuideSeen, entry.instructionHashes, key)
    }

    @Synchronized
    fun putConfirmed(scope: String?, key: String, entry: Entry): Boolean {
        val confirmed = entry.copy(confirmedKey = key)
        entries[key] = confirmed
        if (scope != null) entries[scopeKey(scope, entry.modelId, entry.accountKey)] = confirmed
        return disk?.save(entries) ?: true
    }

    @Synchronized
    fun clear() {
        entries.clear()
        disk?.save(entries)
    }

    @Synchronized
    fun size(): Int = entries.size
}
