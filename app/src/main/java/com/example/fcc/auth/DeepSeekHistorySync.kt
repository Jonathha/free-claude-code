package com.example.fcc.auth

import com.example.fcc.agent.AgentPublicActivityParser
import com.example.fcc.agent.parseResearchCitations
import kotlinx.serialization.json.*

internal data class DeepSeekHistoryMessage(
    val id: Long, val parentId: Long?, val role: String,
    val text: String, val finished: Boolean, val textOnly: Boolean,
    val fileIds: Set<String>? = emptySet(),
)

/** Only the active, fully connected branch is eligible for append-only sync. */
internal fun parseDeepSeekHistory(raw: String, chatId: String): List<DeepSeekHistoryMessage>? = runCatching {
    val root = Json.parseToJsonElement(raw).jsonObject
    if (root["code"]?.jsonPrimitive?.intOrNull != 0) return null
    val data = root["data"]?.jsonObject ?: return null
    if (data["biz_code"]?.jsonPrimitive?.intOrNull?.let { it != 0 } == true) return null
    val biz = data["biz_data"]?.jsonObject ?: return null
    val session = biz["chat_session"]?.jsonObject ?: return null
    if (session["id"]?.jsonPrimitive?.contentOrNull != chatId) return null
    val tipValue = session["current_message_id"] ?: return null
    val rawMessages = biz["chat_messages"]?.jsonArray ?: return null
    if (rawMessages.size > 10000 || biz["has_more"]?.jsonPrimitive?.booleanOrNull == true) return null
    // An explicitly empty, complete session is different from an unavailable history.
    if (rawMessages.isEmpty() && (tipValue == JsonNull || tipValue.jsonPrimitive.longOrNull == 0L))
        return emptyList()
    val tip = tipValue.jsonPrimitive.longOrNull ?: return null
    val byId = LinkedHashMap<Long, DeepSeekHistoryMessage>()
    for (item in rawMessages) {
        val msg = item.jsonObject
        val id = msg["message_id"]?.jsonPrimitive?.longOrNull ?: return null
        val parent = msg["parent_id"] ?: return null
        val parentId = if (parent == JsonNull) null else parent.jsonPrimitive.longOrNull ?: return null
        if (id <= 0 || (parentId != null && parentId <= 0)) return null
        val role = msg["role"]?.jsonPrimitive?.contentOrNull?.lowercase() ?: return null
        if (role != "user" && role != "assistant") return null
        val kind = if (role == "user") "REQUEST" else "RESPONSE"
        val fragments = msg["fragments"]?.jsonArray ?: return null
        val types = fragments.map { it.jsonObject["type"]?.jsonPrimitive?.contentOrNull ?: return null }
        val text = fragments.mapNotNull { fragment ->
            val obj = fragment.jsonObject
            if (obj["type"]?.jsonPrimitive?.contentOrNull == kind)
                obj["content"]?.jsonPrimitive?.takeIf { it.isString }?.content ?: return null
            else null
        }.joinToString("")
        val finished = msg["status"]?.jsonPrimitive?.contentOrNull == "FINISHED" &&
            msg["has_pending_fragment"]?.jsonPrimitive?.booleanOrNull != true
        val fileIds = deepSeekHistoryFileIds(msg, fragments)
        val textOnly = fileIds == emptySet<String>() && types.all { it == kind || (role == "assistant" && it == "THINK") } &&
            listOf("files", "attachments", "images", "ref_file_ids").none { key ->
                val value = msg[key]
                value != null && value != JsonNull && (value !is JsonArray || value.isNotEmpty())
            }
        if (byId.put(id, DeepSeekHistoryMessage(id, parentId, role, text, finished, textOnly, fileIds)) != null) return null
    }
    val chain = mutableListOf<DeepSeekHistoryMessage>()
    val seen = HashSet<Long>()
    var cursor: Long? = tip
    while (cursor != null) {
        val message = byId[cursor] ?: return null
        if (!seen.add(message.id)) return null
        chain += message
        cursor = message.parentId
    }
    chain.reverse()
    if (chain.firstOrNull()?.role != "user" ||
        chain.zipWithNext().any { (a, b) -> a.role == b.role }) return null
    chain
}.getOrNull()

internal fun deepSeekHistoryPublicText(text: String): String {
    val parser = AgentPublicActivityParser()
    val visible = StringBuilder()
    val scanner = DeepSeekTerminalScanner(DeepSeekWebTerminal.MAX_FRAME_LENGTH, historyOnly = true)
    parser.accept(scanner.accept(stripInternalHistoryRecords(text)), { visible.append(it) }, {})
    parser.accept(scanner.finish(), { visible.append(it) }, {})
    parser.finish({ visible.append(it) }, {})
    return visible.toString()
}

private val INTERNAL_HISTORY_RECORDS = listOf("[tool:", "[REGISTRO INTERNO]", "[FCC_PENDING_TOOL]", "[FCC_SESSION_SCOPE:")
private val INTERNAL_HISTORY_ENVELOPES = listOf("[Resultado da ferramenta]", "[MEMÓRIA INTERNA DE CONTINUIDADE", "[Instruções]", "[Histórico da conversa]")
private val INTERNAL_HISTORY_FENCE = Regex("""^ {0,3}(`{3,}|~{3,})(.*)$""")

/** Only stored, non-executing synthetic records are filtered here; ordinary code stays literal. */
private fun stripInternalHistoryRecords(text: String): String {
    if ((INTERNAL_HISTORY_RECORDS + INTERNAL_HISTORY_ENVELOPES).none { text.contains(it, ignoreCase = true) }) return text
    return buildString(text.length) {
        var start = 0
        var fence: String? = null
        var envelope = false
        while (start < text.length) {
            val newline = text.indexOf('\n', start)
            val end = if (newline < 0) text.length else newline + 1
            val line = text.substring(start, end)
            val trimmed = line.trim()
            val marker = INTERNAL_HISTORY_FENCE.matchEntire(line.trimEnd('\r', '\n'))
            val publicBoundary = trimmed.equals("[[FCC_FINAL]]", true) ||
                trimmed.equals("[[FCC_UPDATE]]", true) || trimmed.equals("[[FCC_WORK_BEGIN]]", true)
            if (envelope && publicBoundary) envelope = false
            if (!envelope && fence == null && INTERNAL_HISTORY_ENVELOPES.any { trimmed.startsWith(it, true) }) envelope = true
            val internal = fence == null && INTERNAL_HISTORY_RECORDS.any { trimmed.startsWith(it, true) }
            if (!envelope && !internal) {
                append(line)
                if (marker != null) {
                    val token = marker.groupValues[1]
                    val current = fence
                    if (current == null) fence = token
                    else if (token.first() == current.first() && token.length >= current.length && marker.groupValues[2].isBlank()) fence = null
                }
            }
            start = end
        }
    }
}

internal fun containsDeepSeekInternalHistory(text: String): Boolean =
    listOf("<fcc-terminal", "</fcc-terminal", "DSML", "[[FCC_", "[FCC_PENDING_TOOL]",
        "[FCC_SESSION_SCOPE:", "[tool:", "[REGISTRO INTERNO]", "[MEMÓRIA INTERNA DE CONTINUIDADE",
        "[Instruções]", "[Resultado da ferramenta]", "[Histórico da conversa]").any {
        text.contains(it, ignoreCase = true)
    }

private fun deepSeekHistoryVisibleText(text: String): String =
    parseResearchCitations(deepSeekHistoryPublicText(text)).text.trim()

/** A remote edit, regeneration, unfinished turn or ambiguous anchor must not overwrite local data. */
internal fun deepSeekHistorySuffix(
    branch: List<DeepSeekHistoryMessage>, promptHash: String, localAnswer: String,
    anchorIds: Pair<Long, Long>? = null,
): List<DeepSeekHistoryMessage>? {
    if (localAnswer.isBlank()) return null
    val anchors = branch.indices.filter { index ->
        val message = branch[index]
        val answer = branch.getOrNull(index + 1)
        (anchorIds == null || (message.id == anchorIds.first && answer?.id == anchorIds.second)) &&
            message.role == "user" && message.finished &&
            deepSeekHistoryMatchesPrompt(message, promptHash) &&
            answer?.role == "assistant" && answer.finished &&
            deepSeekHistoryVisibleText(answer.text) == localAnswer.trim()
    }
    if (anchors.size != 1) return null
    val tail = branch.drop(anchors.single() + 2)
    if (tail.size % 2 != 0 || tail.any { !it.finished || !it.textOnly || it.text.isBlank() }) return null
    // Never import internal tool protocol or instruction blocks as user-visible messages.
    if (tail.any { containsDeepSeekInternalHistory(it.text) }) return null
    return tail
}
