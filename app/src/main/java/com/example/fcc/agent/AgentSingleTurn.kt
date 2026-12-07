package com.example.fcc.agent

import kotlinx.serialization.json.JsonObject

internal sealed interface TurnStep {
    data class Failed(val error: String) : TurnStep
    data class ToolCalls(val calls: List<ParsedToolCall>) : TurnStep
    data object ContinueTokens : TurnStep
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
    val instructions = withAgentEngineeringGuidance(
        agentEffortBlocks(cfg.reasoningPolicy) + toolExecutor.workspaceInstruction() + agentInstructionBlocks(cfg, state.hasInvestigationResult),
    )
    if (!deepSeekToolFormatRepair) compactActiveConversation(systemPrompt, toolsSchema, conversation, state, instructions)
    val requestPayload = buildAgentRequestPayload(
        model = cfg.model,
        systemPrompt = systemPrompt,
        toolsSchema = toolsSchema,
        messages = conversation,
        instructionBlocks = instructions,
        deepSeekToolFormatRepair = deepSeekToolFormatRepair,
    )
    val previousStepCount = state.steps.size
    val turnOutcome = streamSingleModelCall(
        cfg = cfg,
        payload = requestPayload,
        visibleText = state.visibleText,
        thinkingText = state.thinkingText,
        steps = state.steps,
        publicActivityCarry = state.publicActivityCarry,
        emitProgress = { phase, label -> state.emit(phase, label) },
    )
    if (turnOutcome.errorMessage != null) {
        state.steps.indices.forEach { index ->
            if (state.steps[index].status == AgentStepStatus.RUNNING)
                state.steps[index] = state.steps[index].copy(status = AgentStepStatus.ERROR)
        }
        return TurnStep.Failed(turnOutcome.errorMessage)
    }
    appendAssistantTurn(conversation, turnOutcome)
    if (turnOutcome.stopReason == DEEPSEEK_TOOL_FORMAT_REJECTED) return TurnStep.RepairDeepSeekToolFormat
    if (turnOutcome.toolCalls.isNotEmpty()) {
        return TurnStep.ToolCalls(turnOutcome.toolCalls)
    }
    if (turnOutcome.stopReason != "max_tokens" && turnOutcome.turnText.isBlank() &&
        (turnOutcome.workNotes.isNotBlank() || state.steps.drop(previousStepCount).any { it.toolName == "progress_note" })) {
        return TurnStep.FinishWorkOnly
    }
    if (turnOutcome.stopReason == "incomplete_work") {
        if (allowTokenContinuation && turnOutcome.turnText.isBlank() && turnOutcome.workNotes.isNotBlank())
            return TurnStep.ContinueTokens
        return TurnStep.Failed("O modelo não separou a resposta do planejamento. Tente novamente.")
    }
    if (turnOutcome.stopReason == "max_tokens") {
        if (allowTokenContinuation) return TurnStep.ContinueTokens
        if (turnOutcome.turnText.isBlank() && turnOutcome.workNotes.isNotBlank())
            return TurnStep.Failed("O limite de geração foi atingido antes da resposta final.")
    }
    return TurnStep.Completed
}
