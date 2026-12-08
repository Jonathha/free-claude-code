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
): TurnStep {
    val cfg = configProvider()
    val route = cfg.resolveRoute(cfg.model)
    val instructions = withAgentEngineeringGuidance(
        agentEffortBlocks(cfg.reasoningPolicy) + toolExecutor.workspaceInstruction() + agentInstructionBlocks(cfg, state.hasInvestigationResult),
    )
    fun payload() = buildAgentRequestPayload(
        model = cfg.model,
        systemPrompt = systemPrompt,
        toolsSchema = toolsSchema,
        messages = conversation,
        instructionBlocks = instructions,
        deepSeekToolFormatRepair = deepSeekToolFormatRepair,
    )
    val unconfirmedEdit = route.primary.providerId == "deepseek_web" &&
        DeepSeekWebLocalRuns.find(payload())?.let { it.isEdit && !it.remoteEditConfirmed } == true
    val canCompact = !deepSeekToolFormatRepair && !unconfirmedEdit
    if (canCompact) compactActiveConversation(
        cfg, route.primary, systemPrompt, toolsSchema, conversation, state, instructions,
    )
    val previousStepCount = state.steps.size
    val previousSteps = state.steps.toList()
    val previousTextLength = state.visibleText.length
    val previousThinkingLength = state.thinkingText.length
    suspend fun call() = streamSingleModelCall(
        cfg = cfg,
        payload = payload(),
        visibleText = state.visibleText,
        thinkingText = state.thinkingText,
        steps = state.steps,
        publicActivityCarry = state.publicActivityCarry,
        emitProgress = { phase, label -> state.emit(phase, label) },
    )
    var turnOutcome = call()
    val rejectedTarget = turnOutcome.targetRef?.let { ref ->
        (listOf(route.primary) + route.fallbacks).firstOrNull { it.fullRef == ref }
    } ?: route.primary.takeIf { turnOutcome.targetRef == null && route.fallbacks.isEmpty() }
    // Retry only before any output or tool activity from this call was published.
    if (canCompact && rejectedTarget != null && isContextLimitError(turnOutcome.errorMessage) &&
        state.visibleText.length == previousTextLength && state.thinkingText.length == previousThinkingLength &&
        state.steps.size == previousStepCount &&
        compactActiveConversation(
            cfg, rejectedTarget, systemPrompt, toolsSchema, conversation, state, instructions, force = true,
        )) {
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
        state.steps.indices.forEach { index ->
            if (state.steps[index].status == AgentStepStatus.RUNNING)
                state.steps[index] = state.steps[index].copy(status = AgentStepStatus.ERROR)
        }
        return TurnStep.Failed(error)
    }
    appendAssistantTurn(conversation, turnOutcome)
    if (turnOutcome.stopReason == DEEPSEEK_TOOL_FORMAT_REJECTED) return TurnStep.RepairDeepSeekToolFormat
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
    return TurnStep.Completed
}
