package com.example.fcc.auth

import java.security.MessageDigest

internal typealias DeepSeekTurn = Pair<String, String>

internal data class DeepSeekWebPendingTurn(
    val key: String,
    val modelId: String,
    val accountKey: String,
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
 * Uma entrada é consumida ao ser usada: só um turno concluído com sucesso grava a próxima,
 * então edição, regeneração ou falha caem no comportamento antigo (chat novo com histórico).
 */
internal class DeepSeekWebChatSessions(private val maxEntries: Int = 64) {

    data class Entry(val chatId: String, val modelId: String, val accountKey: String)

    data class Continuation(val chatId: String, val newTurns: List<DeepSeekTurn>)

    private val entries = object : LinkedHashMap<String, Entry>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?): Boolean =
            size > maxEntries
    }

    /**
     * [hashes] vem de [DeepSeekWebFingerprint.chain] para [turns].
     * Procura o maior prefixo do histórico que seja exatamente uma requisição já concluída.
     * Devolve só os turnos que o DeepSeek ainda não viu, ou null se não for continuação segura.
     */
    @Synchronized
    fun take(
        hashes: List<String>,
        turns: List<DeepSeekTurn>,
        modelId: String,
        accountKey: String,
    ): Continuation? {
        if (turns.size < 2 || hashes.size != turns.size + 1) return null
        if (turns.last().first != "user") return null
        for (k in turns.size - 1 downTo 1) {
            val entry = entries.remove(hashes[k]) ?: continue
            if (entry.modelId != modelId || entry.accountKey != accountKey) return null
            val start = if (turns[k].first == "assistant") k + 1 else k
            val fresh = turns.subList(start, turns.size)
            if (fresh.isEmpty()) return null
            return Continuation(entry.chatId, fresh.toList())
        }
        return null
    }

    @Synchronized
    fun put(key: String, entry: Entry) {
        entries[key] = entry
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }

    @Synchronized
    fun size(): Int = entries.size
}
