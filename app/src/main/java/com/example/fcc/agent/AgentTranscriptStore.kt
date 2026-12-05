package com.example.fcc.agent

import android.util.AtomicFile
import java.io.File
import kotlinx.serialization.json.*
import com.example.fcc.secrets.SecretRedactor

class AgentTranscriptStore(private val file: File, private val redactor: SecretRedactor) {
    internal fun load(anchor: String?): List<JsonObject>? {
        if (anchor == null) return null
        return runCatching {
            val root = Json.parseToJsonElement(AtomicFile(file).readFully().toString(Charsets.UTF_8)).jsonObject
            if (root["anchor"]?.jsonPrimitive?.contentOrNull != anchor) return null
            root["messages"]?.jsonArray?.map { it.jsonObject }
        }.getOrNull()
    }

    internal fun save(anchor: String, messages: List<JsonObject>) {
        file.parentFile?.mkdirs()
        val payload = buildJsonObject {
            put("anchor", anchor)
            put("messages", redactElement(JsonArray(messages), redactor))
        }.toString().toByteArray(Charsets.UTF_8)
        val atomic = AtomicFile(file)
        val stream = atomic.startWrite()
        try {
            stream.write(payload)
            atomic.finishWrite(stream)
        } catch (e: Exception) {
            atomic.failWrite(stream)
            throw e
        }
    }
}

private fun redactElement(element: JsonElement, redactor: SecretRedactor): JsonElement = when (element) {
    is JsonObject -> JsonObject(element.mapValues { redactElement(it.value, redactor) })
    is JsonArray -> JsonArray(element.map { redactElement(it, redactor) })
    is JsonPrimitive -> if (element.isString) JsonPrimitive(redactor.redact(element.content)) else element
}
