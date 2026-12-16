package com.example.fcc.agent

import android.util.AtomicFile
import java.io.File
import kotlinx.serialization.json.*
import com.example.fcc.secrets.SecretRedactor

@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
class AgentTranscriptStore(private val file: File, private val redactor: SecretRedactor) {
    private val activities = AgentActivityStore(File(file.parentFile, "activities"))

    internal fun forEditScope(scope: String): AgentTranscriptStore {
        val id = java.util.UUID.fromString(scope).toString()
        require(id == scope)
        return AgentTranscriptStore(File(file.parentFile, "transcript-edit-$id.json"), redactor)
    }

    internal fun saveActivity(anchor: String, detail: AgentActivityDetail): String = activities.save(anchor, detail)

    internal fun load(anchor: String?, expectedPrefix: String? = null): List<JsonObject>? {
        if (anchor == null) return null
        return loadFrom(file, anchor, expectedPrefix, false)
            ?: if (expectedPrefix != null) completedFile(anchor)?.let { loadFrom(it, anchor, expectedPrefix, true) } else null
    }

    private fun loadFrom(source: File, anchor: String, expectedPrefix: String?, strict: Boolean): List<JsonObject>? =
        runCatching {
            val root = AtomicFile(source).openRead().use { Json.decodeFromStream(JsonElement.serializer(), it) }.jsonObject
            if (root["anchor"]?.jsonPrimitive?.contentOrNull != anchor) return@runCatching null
            val savedPrefix = root["history_prefix"]?.jsonPrimitive?.contentOrNull
            if (expectedPrefix != null && (strict || savedPrefix != null) && expectedPrefix != savedPrefix) return@runCatching null
            val messages = root["messages"]?.jsonArray?.map { it.jsonObject } ?: return@runCatching null
            val covered = coveredToolIds(messages) + (root["covered_tool_ids"] as? JsonArray).orEmpty()
                .mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            val note = recoveryNote(activities.recoveryNotes(anchor, covered))
            if (note == null) messages else messages + note
        }.getOrNull()

    private fun completedFile(anchor: String): File? =
        anchor.takeIf { it.matches(Regex("[A-Za-z0-9_-]{1,128}")) }?.let {
            File(file.parentFile, "completed-transcripts/$it.json")
        }

    internal fun saveCompleted(anchor: String, messages: List<JsonObject>, covered: Set<String>, prefix: String?) {
        if (prefix == null) return
        val target = completedFile(anchor) ?: return
        // The main checkpoint is still authoritative if a secondary snapshot cannot be saved.
        runCatching {
            write(target, anchor, messages, covered, prefix)
            var total = 0L
            val limit = 32L * 1024 * 1024
            target.parentFile?.listFiles { f -> f.isFile && f.extension == "json" }
                ?.sortedByDescending { it.lastModified() }?.forEachIndexed { index, saved ->
                    total += saved.length()
                    if (index >= 8 || total > limit) AtomicFile(saved).delete()
                }
        }
    }

    internal fun save(anchor: String, messages: List<JsonObject>, covered: Set<String> = emptySet(), prefix: String? = null) {
        write(file, anchor, messages, covered, prefix)
        pruneCompactionArchives(File(file.parentFile, "archives"))
    }

    internal fun archive(anchor: String, messages: List<JsonObject>) {
        val target = File(file.parentFile, "archives/${java.util.UUID.randomUUID()}.json")
        write(target, anchor, messages)
    }

    private fun write(target: File, anchor: String, messages: List<JsonObject>, covered: Set<String> = emptySet(), prefix: String? = null) {
        target.parentFile?.mkdirs()
        val payload = buildJsonObject {
            put("anchor", anchor)
            if (prefix != null) put("history_prefix", prefix)
            put("covered_tool_ids", JsonArray(covered.map { JsonPrimitive(it) }))
            put("messages", JsonArray(redactTranscriptMessages(messages, redactor.snapshot())))
        }
        val atomic = AtomicFile(target)
        val stream = atomic.startWrite()
        try {
            Json.encodeToStream(JsonObject.serializer(), payload, stream)
            atomic.finishWrite(stream)
        } catch (e: Exception) {
            atomic.failWrite(stream)
            throw e
        }
    }
}

internal fun redactTranscriptMessages(messages: List<JsonObject>, redactor: (String) -> String): List<JsonObject> =
    messages.map { redactElement(it, redactor).jsonObject }

private fun redactElement(element: JsonElement, redactor: (String) -> String): JsonElement = when (element) {
    is JsonObject -> JsonObject(element.mapValues { redactElement(it.value, redactor) })
    is JsonArray -> JsonArray(element.map { redactElement(it, redactor) })
    is JsonPrimitive -> if (element.isString) JsonPrimitive(redactor(element.content)) else element
}
