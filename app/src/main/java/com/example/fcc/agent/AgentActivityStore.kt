package com.example.fcc.agent

import android.util.AtomicFile
import java.io.File
import kotlinx.serialization.json.Json

internal class AgentActivityStore(private val root: File) {
    fun save(anchor: String, detail: AgentActivityDetail): String {
        require(isActivityId(anchor) && isActivityId(detail.stepId))
        val file = File(root, "$anchor/${detail.stepId}.json")
        file.parentFile?.mkdirs()
        val atomic = AtomicFile(file)
        val stream = atomic.startWrite()
        try {
            stream.write(Json.encodeToString(AgentActivityDetail.serializer(), detail).toByteArray(Charsets.UTF_8))
            atomic.finishWrite(stream)
        } catch (e: Exception) {
            atomic.failWrite(stream)
            throw e
        }
        return file.absolutePath
    }

    fun recoveryNotes(anchor: String, covered: Set<String>): List<AgentActivityDetail> {
        if (!isActivityId(anchor)) return emptyList()
        return File(root, anchor).listFiles().orEmpty()
            .filter { it.isFile && it.name.endsWith(".json") }
            .mapNotNull { readAgentActivity(it) }
            .filter { it.toolUseId !in covered }
            .sortedBy { it.timestampMs }
    }
}

internal fun readAgentActivity(file: File): AgentActivityDetail? = runCatching {
    require(file.length() <= 2 * 1024 * 1024)
    Json.decodeFromString(AgentActivityDetail.serializer(), AtomicFile(file).readFully().toString(Charsets.UTF_8))
}.getOrNull()

private fun isActivityId(value: String) = value.matches(Regex("[A-Za-z0-9_-]{1,128}"))
