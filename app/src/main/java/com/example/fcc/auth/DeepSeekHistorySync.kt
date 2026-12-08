package com.example.fcc.auth

import com.example.fcc.agent.AgentPublicActivityParser
import com.example.fcc.agent.parseResearchCitations
import kotlinx.serialization.json.*

internal data class DeepSeekHistoryMessage(
    val id: Long, val parentId: Long?, val role: String,
    val text: String, val finished: Boolean, val textOnly: Boolean,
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
    val tip = session["current_message_id"]?.jsonPrimitive?.longOrNull ?: return null
    val rawMessages = biz["chat_messages"]?.jsonArray ?: return null
    if (rawMessages.size > 10000 || biz["has_more"]?.jsonPrimitive?.booleanOrNull == true) return null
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
        val textOnly = types.all { it == kind || (role == "assistant" && it == "THINK") } &&
            listOf("files", "attachments", "images").none { key ->
                val value = msg[key]
                value != null && value != JsonNull && (value !is JsonArray || value.isNotEmpty())
            }
        if (byId.put(id, DeepSeekHistoryMessage(id, parentId, role, text, finished, textOnly)) != null) return null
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
    parser.accept(text, { visible.append(it) }, {})
    parser.finish({ visible.append(it) }, {})
    return visible.toString()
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
            deepSeekWebPromptHash(message.text) == promptHash &&
            answer?.role == "assistant" && answer.finished &&
            deepSeekHistoryVisibleText(answer.text) == localAnswer.trim()
    }
    if (anchors.size != 1) return null
    val tail = branch.drop(anchors.single() + 2)
    if (tail.size % 2 != 0 || tail.any { !it.finished || !it.textOnly || it.text.isBlank() }) return null
    // Never import internal tool protocol or instruction blocks as user-visible messages.
    if (tail.any { it.text.contains("<fcc-terminal:") || it.text.contains("DSML") ||
            it.text.contains("[[FCC_ACTIVITY", ignoreCase = true) ||
            it.text.contains("[[FCC_WORK", ignoreCase = true) || it.text.contains("[[FCC_FINAL", ignoreCase = true) || it.text.startsWith("[Instruções]") ||
            it.text.startsWith("[Resultado da ferramenta]") }) return null
    return tail
}
