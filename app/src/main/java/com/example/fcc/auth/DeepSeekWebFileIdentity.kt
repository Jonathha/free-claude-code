package com.example.fcc.auth

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

private val FILE_ID = Regex("[A-Za-z0-9_-]{1,128}")
private val FILE_PROMPT = Regex("file:([A-Za-z0-9_-]{1,128}):[a-f0-9]{64}")

internal fun isDeepSeekFileId(value: String): Boolean = FILE_ID.matches(value)

internal fun deepSeekFilePromptIdentity(fileId: String, originalHash: String): String =
    "file:$fileId:$originalHash"

internal fun isDeepSeekFilePrompt(identity: String): Boolean = FILE_PROMPT.matches(identity)

internal fun deepSeekHistoryMatchesPrompt(message: DeepSeekHistoryMessage, identity: String): Boolean {
    val file = FILE_PROMPT.matchEntire(identity)
    return if (file != null) {
        message.role == "user" && message.text.isBlank() && message.fileIds == setOf(file.groupValues[1])
    } else message.fileIds == emptySet<String>() && deepSeekWebPromptHash(message.text) == identity
}

// Read explicit identifiers only. File names and empty text alone never prove identity.
internal fun deepSeekHistoryFileIds(message: JsonObject, fragments: JsonArray): Set<String>? {
    val ids = linkedSetOf<String>()
    fun addFiles(value: JsonElement?): Boolean {
        if (value == null || value == JsonNull) return true
        val files = value as? JsonArray ?: return false
        for (file in files) {
            val id = when (file) {
                is JsonObject -> (file["id"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
                is JsonPrimitive -> file.takeIf { it.isString }?.contentOrNull
                else -> null
            }
            if (id == null || !isDeepSeekFileId(id)) return false
            ids.add(id)
        }
        return true
    }
    if (!addFiles(message["ref_file_ids"]) || !addFiles(message["files"]) ||
        !addFiles(message["attachments"]) || !addFiles(message["images"])) return null
    for (fragment in fragments) {
        val obj = fragment as? JsonObject ?: return null
        if ((obj["type"] as? JsonPrimitive)?.contentOrNull == "FILE") {
            val files = obj["files"] as? JsonArray ?: return null
            if (files.isEmpty() || !addFiles(files)) return null
        }
    }
    return ids
}
