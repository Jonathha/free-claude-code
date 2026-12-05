package com.example.fcc.agent

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** Stops exact repeating batches or alternating batches; changed arguments reset the pattern. */
internal class AgentLoopGuard {
    private val history = ArrayDeque<List<Pair<String, JsonElement>>>()

    fun isRepeated(calls: List<ParsedToolCall>): Boolean {
        val signature = calls.map { it.name to canonical(it.input) }
        history.addLast(signature)
        while (history.size > 6) history.removeFirst()
        val recent = history.toList()
        return (recent.size >= 4 && recent.takeLast(4).all { it == signature }) ||
            (recent.size == 6 && recent[0] == recent[2] && recent[2] == recent[4] &&
                recent[1] == recent[3] && recent[3] == recent[5])
    }

    private fun canonical(value: JsonElement): JsonElement = when (value) {
        is JsonObject -> JsonObject(value.toSortedMap().mapValues { canonical(it.value) })
        is JsonArray -> JsonArray(value.map(::canonical))
        else -> value
    }
}
