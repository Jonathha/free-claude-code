package com.example.fcc.agent

import android.util.AtomicFile
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToStream
import kotlinx.serialization.json.decodeFromStream

@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
internal class AgentActivityStore(private val root: File) {
    fun save(anchor: String, detail: AgentActivityDetail): String {
        require(isActivityId(anchor) && isActivityId(detail.stepId))
        val file = File(root, "$anchor/${detail.stepId}.json")
        file.parentFile?.mkdirs()
        val atomic = AtomicFile(file)
        val stream = atomic.startWrite()
        try {
            Json.encodeToStream(AgentActivityDetail.serializer(), detail, stream)
            atomic.finishWrite(stream)
        } catch (e: Exception) {
            atomic.failWrite(stream)
            throw e
        }
        return file.absolutePath
    }

    fun recoveryNotes(anchor: String, covered: Set<String>): List<AgentActivityDetail> {
        if (!isActivityId(anchor)) return emptyList()
        val recent = java.util.PriorityQueue<AgentActivityDetail>(compareBy { it.timestampMs })
        File(root, anchor).listFiles().orEmpty().forEach { file ->
            if (!file.isFile || !file.name.endsWith(".json")) return@forEach
            val event = readAgentActivity(file) ?: return@forEach
            if (event.toolUseId in covered) return@forEach
            recent.add(event)
            if (recent.size > 30) recent.poll()
        }
        return recent.sortedBy { it.timestampMs }
    }
}

@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
internal fun readAgentActivity(file: File): AgentActivityDetail? = runCatching {
    require(file.length() <= 2 * 1024 * 1024)
    AtomicFile(file).openRead().use { Json.decodeFromStream(AgentActivityDetail.serializer(), it) }
}.getOrNull()

private fun isActivityId(value: String) = value.matches(Regex("[A-Za-z0-9_-]{1,128}"))
