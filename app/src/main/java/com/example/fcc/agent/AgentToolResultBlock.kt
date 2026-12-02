package com.example.fcc.agent

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun AgentStepRecord.upsertInto(steps: MutableList<AgentStepRecord>) {
    val idx = steps.indexOfFirst { it.id == id }
    if (idx >= 0) {
        steps[idx] = this
    } else {
        steps += this
    }
}

internal fun buildToolResultBlock(toolCall: ParsedToolCall, execResult: ToolExecutionResult): JsonObject =
    buildJsonObject {
        put("type", "tool_result")
        put("tool_use_id", toolCall.id)
        put("content", execResult.output)
        if (execResult.isError) {
            put("is_error", true)
        }
    }
