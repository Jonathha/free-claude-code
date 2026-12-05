package com.example.fcc.agent

import kotlinx.serialization.json.JsonObject

internal suspend fun AgentOrchestratorEngine.executeSingleToolCall(
    toolCall: ParsedToolCall,
    state: AgentRunState,
): JsonObject {
    val (pendingTitle, pendingDetail, iconKind) = toolExecutor.describePendingStep(
        toolName = toolCall.name,
        args = toolCall.input,
    )
    val runningStep = AgentStepRecord(
        id = toolCall.stepId,
        title = pendingTitle,
        detail = pendingDetail,
        toolName = toolCall.name,
        status = AgentStepStatus.RUNNING,
        iconKind = iconKind,
        requestDetail = toolExecutor.secretRedactor.redact(toolCall.input.toString()).take(24_000),
        textOffset = state.steps.firstOrNull { it.id == toolCall.stepId }?.textOffset
            ?: state.visibleText.length,
    )
    runningStep.upsertInto(state.steps)
    state.emit(AgentPhase.EXECUTING_TOOLS, pendingTitle)

    val execResult = toolCall.validationError?.let {
        ToolExecutionResult(false, it, stepTitle = "Argumentos inválidos")
    } ?: toolExecutor.execute(toolCall.name, toolCall.input)
    val finishedStep = runningStep.copy(
        title = execResult.stepTitle,
        detail = execResult.stepDetail,
        resultDetail = execResult.output.take(32_000),
        status = if (execResult.ok) AgentStepStatus.DONE else AgentStepStatus.ERROR,
    )
    finishedStep.upsertInto(state.steps)
    execResult.previewArtifact?.let { artifact ->
        state.previews.removeAll { it.filePath == artifact.filePath }
        state.previews += artifact
    }
    state.emit(AgentPhase.ANALYZING_RESULTS, execResult.stepTitle)

    return buildToolResultBlock(toolCall, execResult)
}
