package com.example.fcc.agent

import kotlinx.serialization.json.JsonObject
import kotlinx.coroutines.CancellationException

internal fun AgentOrchestratorEngine.finishToolCall(
    prepared: PreparedAgentToolCall, execResult: ToolExecutionResult, state: AgentRunState,
    protocolResult: String? = null,
): JsonObject {
    val toolCall = prepared.call
    val runningStep = prepared.runningStep
    val status = if (execResult.ok) AgentStepStatus.DONE else AgentStepStatus.ERROR
    if (!execResult.ok) {
        val name = toolCall.name.take(64).filter { it.isLetterOrDigit() || it == '_' }
        val reason = if (toolCall.name in FILE_PATH_TOOLS) execResult.stepTitle.take(80) else ""
        com.example.fcc.diagnostics.DiagnosticLog.record("WARN", "Agent",
            "Ferramenta falhou: " + name + reason.takeIf { it.isNotBlank() }?.let { " | $it" }.orEmpty())
    }
    val isMemory = toolCall.name in PROJECT_MEMORY_TOOLS
    val title = completedActivityTitle(toolCall, runningStep, execResult)
    val finishedPath = if (isMemory) null else state.recordActivity(prepared.detail.copy(title = title,
        result = execResult.output.take(128_000), status = status, diff = execResult.fileDiff,
        protocolResult = protocolResult?.take(128_000)))
    state.completedToolIds += toolCall.id
    val finishedStep = runningStep.copy(
        title = title,
        detail = execResult.stepDetail,
        resultDetail = if (finishedPath == null && !isMemory) execResult.output.take(32_000) else "",
        activityPath = finishedPath ?: runningStep.activityPath,
        diffPreview = execResult.fileDiff?.preview(),
        status = status,
    )
    finishedStep.upsertInto(state.steps)
    execResult.previewArtifact?.let { artifact ->
        state.previews.removeAll { it.filePath == artifact.filePath }
        state.previews += artifact
    }
    state.emit(AgentPhase.ANALYZING_RESULTS, title)
    return buildToolResultBlock(toolCall, execResult)
}

internal suspend fun AgentOrchestratorEngine.executePreparedTool(call: ParsedToolCall): ToolExecutionResult {
    call.validationError?.let { return ToolExecutionResult(false, it, stepTitle = "Argumentos inválidos") }
    val monitored = call.name in setOf("run_terminal_command", "git_clone", "read_file", "run_subagent")
    val runtime = Runtime.getRuntime()
    fun logMemory(stage: String) {
        if (monitored) com.example.fcc.diagnostics.DiagnosticLog.record("INFO", "Agent",
            "${call.name} $stage | heap KB: ${(runtime.totalMemory() - runtime.freeMemory()) / 1024} / ${runtime.maxMemory() / 1024}")
    }
    logMemory("início")
    return try {
        if (call.name == "run_subagent") executeSubagent(call.input)
        else toolExecutor.execute(call.name, call.input)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        com.example.fcc.diagnostics.DiagnosticLog.exception("Agent", error)
        ToolExecutionResult(false, "Ferramenta interrompida (${error.javaClass.simpleName}). Verifique o estado antes de repetir; continue as etapas independentes.",
            stepTitle = "Falha na ferramenta")
    } finally {
        logMemory("fim")
    }
}
