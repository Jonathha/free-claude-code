package com.example.fcc.ui

import com.example.fcc.agent.*
import kotlinx.serialization.json.*
import java.io.File

internal fun restoreAgentAssistantHistory(message: ChatUiMessage, activityRoot: File): List<JsonObject> = buildList {
    val validId = Regex("[A-Za-z0-9_-]{1,128}")
    val text = if (message.isError && message.streamErrorDetail == null) "" else message.text
    var cursor = 0
    for (step in message.agentSteps) {
        if (step.toolName.isBlank() || step.toolName == "progress_note" || step.toolName == CONVERSATION_TITLE_TOOL || step.toolName in PROJECT_MEMORY_TOOLS) continue
        val offset = step.textOffset.coerceIn(cursor, text.length)
        val before = text.substring(cursor, offset)
        cursor = offset
        val activity = if (message.id.matches(validId) && step.id.matches(validId)) {
            val file = File(activityRoot, "${message.id}/${step.id}.json")
            if (isWithinWorkspace(activityRoot, file)) readAgentActivity(file) else null
        } else null
        val args = activity?.let { runCatching { Json.parseToJsonElement(it.request) as? JsonObject }.getOrNull() }
        if (activity == null || activity.stepId != step.id || activity.toolName != step.toolName ||
            activity.toolUseId.isBlank() || args == null) {
            if (before.isNotBlank()) add(restoredAssistantText(before))
            add(agentUserMessage("[REGISTRO INTERNO] ${step.toolName}: ${step.title} (${step.status}). Registro completo indisponível; não presuma resultados."))
            continue
        }
        val call = ParsedToolCall(activity.toolUseId, activity.toolName, args, step.id)
        val blocks = buildAssistantContentBlocks(before, "", listOf(call))
        add(buildJsonObject { put("role", "assistant"); put("content", blocks) })
        val result = if (activity.status == AgentStepStatus.RUNNING) pendingToolResult(call)
        else buildToolResultBlock(call, ToolExecutionResult(
            activity.status == AgentStepStatus.DONE, activity.protocolResult ?: activity.result, stepTitle = activity.title))
        add(buildJsonObject { put("role", "user"); put("content", JsonArray(listOf(result))) })
    }
    val tail = text.substring(cursor)
    if (tail.isNotBlank()) add(restoredAssistantText(tail))
}

private fun restoredAssistantText(text: String) = buildJsonObject {
    put("role", "assistant")
    put("content", text)
}
