package com.example.fcc.agent

import kotlinx.serialization.json.JsonObject

internal fun AgentOrchestratorEngine.finishToolCall(
    prepared: PreparedAgentToolCall, execResult: ToolExecutionResult, state: AgentRunState,
): JsonObject {
    val toolCall = prepared.call
    val runningStep = prepared.runningStep
    val status = if (execResult.ok) AgentStepStatus.DONE else AgentStepStatus.ERROR
    if (!execResult.ok) com.example.fcc.diagnostics.DiagnosticLog.record("WARN", "Agent", "Ferramenta falhou: " + toolCall.name.take(64).filter { it.isLetterOrDigit() || it == '_' })
    val finishedPath = state.recordActivity(prepared.detail.copy(title = execResult.stepTitle,
        result = execResult.output.take(128_000), status = status, diff = execResult.fileDiff))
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

internal suspend fun AgentOrchestratorEngine.executePreparedTool(call: ParsedToolCall): ToolExecutionResult =
    call.validationError?.let { ToolExecutionResult(false, it, stepTitle = "Argumentos inválidos") }
        ?: if (call.name == "run_subagent") executeSubagent(call.input)
        else toolExecutor.execute(call.name, call.input)
