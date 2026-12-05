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
        return runCatching {
            val root = AtomicFile(file).openRead().use { Json.decodeFromStream(JsonElement.serializer(), it) }.jsonObject
            if (root["anchor"]?.jsonPrimitive?.contentOrNull != anchor) return null
            val savedPrefix = root["history_prefix"]?.jsonPrimitive?.contentOrNull
            if (expectedPrefix != null && savedPrefix != null && expectedPrefix != savedPrefix) return null
            val messages = root["messages"]?.jsonArray?.map { it.jsonObject } ?: return null
            val covered = coveredToolIds(messages) + (root["covered_tool_ids"] as? JsonArray).orEmpty()
                .mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            val note = recoveryNote(activities.recoveryNotes(anchor, covered))
            if (note == null) messages else messages + note
        }.getOrNull()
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
            put("messages", redactElement(JsonArray(messages), redactor.snapshot()))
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

private fun redactElement(element: JsonElement, redactor: (String) -> String): JsonElement = when (element) {
    is JsonObject -> JsonObject(element.mapValues { redactElement(it.value, redactor) })
    is JsonArray -> JsonArray(element.map { redactElement(it, redactor) })
    is JsonPrimitive -> if (element.isString) JsonPrimitive(redactor(element.content)) else element
}
