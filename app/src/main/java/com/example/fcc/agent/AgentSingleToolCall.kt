package com.example.fcc.agent

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal suspend fun AgentOrchestratorEngine.executeSingleToolCall(
    toolCall: ParsedToolCall,
    state: AgentRunState,
): JsonObject {
    val (pendingTitle, pendingDetail, iconKind) = toolExecutor.describePendingStep(
        toolName = toolCall.name,
        args = toolCall.input,
    )
    val redact = toolExecutor.secretRedactor.snapshot()
    val safeRequest = redact(toolCall.input.toString()).take(128_000)
    val detail = AgentActivityDetail(toolCall.stepId, toolCall.id, toolCall.name, redact(pendingTitle), safeRequest)
    val activityPath = state.recordActivity(detail)
    val rawPath = (toolCall.input["path"] as? JsonPrimitive)?.contentOrNull.orEmpty()
    val filePath = if (rawPath.isBlank()) "" else redact(toolExecutor.resolveReadablePath(rawPath)?.absolutePath ?: rawPath)
    val runningStep = AgentStepRecord(
        id = toolCall.stepId,
        title = pendingTitle,
        detail = pendingDetail,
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
    state.emit(AgentPhase.EXECUTING_TOOLS, pendingTitle)

    val execResult = toolCall.validationError?.let {
        ToolExecutionResult(false, it, stepTitle = "Argumentos inválidos")
    } ?: toolExecutor.execute(toolCall.name, toolCall.input)
    val status = if (execResult.ok) AgentStepStatus.DONE else AgentStepStatus.ERROR
    val finishedPath = state.recordActivity(detail.copy(title = execResult.stepTitle, result = execResult.output.take(128_000),
        status = status, diff = execResult.fileDiff))
    state.completedToolIds += toolCall.id
    val finishedStep = runningStep.copy(
        title = execResult.stepTitle,
        detail = execResult.stepDetail,
        resultDetail = if (finishedPath == null) execResult.output.take(32_000) else "",
        activityPath = finishedPath ?: runningStep.activityPath,
        diffPreview = execResult.fileDiff?.preview(),
        status = status,
    )
    finishedStep.upsertInto(state.steps)
    execResult.previewArtifact?.let { artifact ->
        state.previews.removeAll { it.filePath == artifact.filePath }
        state.previews += artifact
    }
    state.emit(AgentPhase.ANALYZING_RESULTS, execResult.stepTitle)

    return buildToolResultBlock(toolCall, execResult)
}
