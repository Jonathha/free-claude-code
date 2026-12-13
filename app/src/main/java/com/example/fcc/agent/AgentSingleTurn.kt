package com.example.fcc.agent

import kotlinx.serialization.json.JsonObject
import com.example.fcc.auth.DeepSeekWebLocalRuns

internal sealed interface TurnStep {
    data class Failed(val error: String) : TurnStep
    data class ToolCalls(val calls: List<ParsedToolCall>) : TurnStep
    data class ContinueTokens(val internalWork: Boolean) : TurnStep
    data object ContinueWork : TurnStep
    data object FinishWorkOnly : TurnStep
    data object RepairDeepSeekToolFormat : TurnStep
    data object Completed : TurnStep
}

internal suspend fun AgentOrchestratorEngine.runSingleAgentTurn(
    conversation: MutableList<JsonObject>,
    systemPrompt: String,
    toolsSchema: kotlinx.serialization.json.JsonArray,
    state: AgentRunState,
    allowTokenContinuation: Boolean,
    deepSeekToolFormatRepair: Boolean = false,
    titleInstruction: String? = null,
): TurnStep {
    val cfg = configProvider()
    val route = cfg.resolveRoute(cfg.model)
    val instructions = withAgentEngineeringGuidance(
        agentEffortBlocks(cfg.reasoningPolicy) + toolExecutor.workspaceInstruction() + agentInstructionBlocks(cfg, state.hasInvestigationResult),
    ) + listOfNotNull(titleInstruction)
    fun payload() = buildAgentRequestPayload(
        model = cfg.model,
        systemPrompt = systemPrompt,
        toolsSchema = toolsSchema,
        messages = conversation,
        instructionBlocks = instructions,
        deepSeekToolFormatRepair = deepSeekToolFormatRepair,
    )
    val localRun = DeepSeekWebLocalRuns.find(payload())
    val unconfirmedEdit = route.primary.providerId == "deepseek_web" &&
        localRun?.let { it.isEdit && !it.remoteEditConfirmed } == true
    fun authorizeCompaction() {
        localRun?.authorizedCompactionGeneration = com.example.fcc.auth.deepSeekCompactionGeneration(payload())
    }
    val canCompact = !deepSeekToolFormatRepair && !unconfirmedEdit
    if (canCompact && compactActiveConversation(
        cfg, route.primary, systemPrompt, toolsSchema, conversation, state, instructions,
    )) authorizeCompaction()
    val previousStepCount = state.steps.size
    val previousSteps = state.steps.toList()
    val previousTextLength = state.visibleText.length
    val previousThinkingLength = state.thinkingText.length
    suspend fun call(): StreamTurnOutcome {
        localRun?.completedHistoryWriter = null
        return streamSingleModelCall(
            cfg = cfg,
            payload = payload(),
            visibleText = state.visibleText,
            thinkingText = state.thinkingText,
            steps = state.steps,
            publicActivityCarry = state.publicActivityCarry,
            pendingPublicFoci = state.pendingPublicFoci,
            emitProgress = { phase, label -> state.emit(phase, label) },
        )
    }
    var turnOutcome = call()
    val rejectedTarget = contextLimitRetryTarget(route, turnOutcome)
    // Retry only before any output or tool activity from this call was published.
    if (canCompact && rejectedTarget != null &&
        state.visibleText.length == previousTextLength && state.thinkingText.length == previousThinkingLength &&
        state.steps.size == previousStepCount &&
        compactActiveConversation(
            cfg, rejectedTarget, systemPrompt, toolsSchema, conversation, state, instructions, force = true,
        )) {
        authorizeCompaction()
        throwIfTurnCancelled()
        // A rejected request must not leave a failed progress marker from the previous tool boundary.
        state.steps.clear()
        state.steps.addAll(previousSteps.map {
            if (it.status == AgentStepStatus.RUNNING && it.toolName == "progress_note") it.copy(status = AgentStepStatus.DONE) else it
        })
        turnOutcome = call()
    }
    val error = turnOutcome.errorMessage
    if (error != null) {
        val category = com.example.fcc.diagnostics.diagnosticCategory(error,
            if (turnOutcome.targetRef?.startsWith("deepseek_web/") == true) "DeepSeek-Web" else "Agent")
        com.example.fcc.diagnostics.DiagnosticLog.record("WARN", "Agent",
            "Etapa do modelo interrompida | " + (category ?: "Falha na resposta do provedor") +
                " | AgentSingleTurn.kt:runSingleAgentTurn")
        state.steps.indices.forEach { index ->
            if (state.steps[index].status == AgentStepStatus.RUNNING)
                state.steps[index] = state.steps[index].copy(status = AgentStepStatus.ERROR)
        }
        return TurnStep.Failed(error)
    }
    // The provider has answered the repair request even if its second frame is invalid.
    // Save the request prefix only. An unexecuted tool_use must never enter the transcript.
    if (deepSeekToolFormatRepair) state.checkpoint(conversation)
    state.research.collectNative(turnOutcome.nativeResearch)
    appendAssistantTurn(conversation, turnOutcome)
    if (turnOutcome.stopReason == DEEPSEEK_TOOL_FORMAT_REJECTED) return TurnStep.RepairDeepSeekToolFormat
    state.pendingPublicFoci = turnOutcome.pendingPublicFoci
    if (turnOutcome.toolCalls.isNotEmpty()) {
        return TurnStep.ToolCalls(turnOutcome.toolCalls)
    }
    if (turnOutcome.stopReason != "max_tokens" && turnOutcome.needsContinuation) return TurnStep.ContinueWork
    if (turnOutcome.stopReason != "max_tokens" && turnOutcome.turnText.isBlank() &&
        (turnOutcome.workNotes.isNotBlank() || state.steps.drop(previousStepCount).any { it.toolName == "progress_note" })) {
        return TurnStep.FinishWorkOnly
    }
    if (turnOutcome.stopReason == "incomplete_work") {
        if (allowTokenContinuation && turnOutcome.turnText.isBlank() && turnOutcome.workNotes.isNotBlank())
            return TurnStep.ContinueTokens(internalWork = true)
        return TurnStep.Failed("O modelo não separou a resposta do planejamento. Tente novamente.")
    }
    if (turnOutcome.stopReason == "max_tokens") {
        if (allowTokenContinuation) return TurnStep.ContinueTokens(turnOutcome.needsContinuation)
        return TurnStep.Failed("A resposta ficou incompleta após as tentativas de continuação.")
    }
    state.completedHistoryWriter = localRun?.completedHistoryWriter?.let { writer ->
        { messages: List<JsonObject> -> writer(redactTranscriptMessages(messages, toolExecutor.secretRedactor.snapshot())) }
    }
    return TurnStep.Completed
}
