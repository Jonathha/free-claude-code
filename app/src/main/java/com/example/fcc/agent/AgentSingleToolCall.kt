package com.example.fcc.agent

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal data class PreparedAgentToolCall(
    val call: ParsedToolCall,
    val detail: AgentActivityDetail,
    val runningStep: AgentStepRecord,
)

internal fun AgentOrchestratorEngine.prepareToolCall(
    toolCall: ParsedToolCall,
    state: AgentRunState,
): PreparedAgentToolCall {
    val isMemory = toolCall.name in PROJECT_MEMORY_TOOLS
    val (pendingTitle, pendingDetail, iconKind) = toolExecutor.describePendingStep(
        toolName = toolCall.name,
        args = if (isMemory) JsonObject(emptyMap()) else toolCall.input,
    )
    val redact = toolExecutor.secretRedactor.snapshot()
    val safeRequest = if (isMemory) "" else redact(toolCall.input.toString()).take(128_000)
    val detail = AgentActivityDetail(toolCall.stepId, toolCall.id, toolCall.name, redact(pendingTitle), safeRequest)
    val activityPath = if (isMemory) null else state.recordActivity(detail)
    val rawPath = if (isMemory) "" else (toolCall.input["path"] as? JsonPrimitive)?.contentOrNull.orEmpty()
    val filePath = if (rawPath.isBlank()) "" else redact(toolExecutor.resolveReadablePath(rawPath)?.absolutePath ?: rawPath)
    val runningStep = AgentStepRecord(
        id = toolCall.stepId,
        title = redact(pendingTitle),
        detail = redact(pendingDetail),
        toolName = toolCall.name,
        status = AgentStepStatus.RUNNING,
        iconKind = iconKind,
        requestDetail = if (activityPath == null) safeRequest.take(24_000) else "",
        activityPath = activityPath.orEmpty(),
        filePath = filePath,
        textOffset = state.steps.firstOrNull { it.id == toolCall.stepId }?.textOffset
            ?: state.visibleText.length,
    )
    runningStep.upsertInto(state.steps)
    state.emit(AgentPhase.EXECUTING_TOOLS, runningStep.title)
    return PreparedAgentToolCall(toolCall, detail, runningStep)
}
