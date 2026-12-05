package com.example.fcc.agent

import kotlinx.serialization.json.JsonObject

internal sealed interface TurnStep {
    data class Failed(val error: String) : TurnStep
    data class ToolCalls(val calls: List<ParsedToolCall>) : TurnStep
    data object ContinueTokens : TurnStep
    data object Completed : TurnStep
}

internal suspend fun AgentOrchestratorEngine.runSingleAgentTurn(
    conversation: MutableList<JsonObject>,
    systemPrompt: String,
    toolsSchema: kotlinx.serialization.json.JsonArray,
    state: AgentRunState,
    allowTokenContinuation: Boolean,
): TurnStep {
    compactActiveConversation(systemPrompt, toolsSchema, conversation, state)
    val cfg = configProvider()
    val requestPayload = buildAgentRequestPayload(
        model = cfg.model,
        systemPrompt = systemPrompt,
        toolsSchema = toolsSchema,
        messages = conversation,
    )
    val turnOutcome = streamSingleModelCall(
        cfg = cfg,
        payload = requestPayload,
        visibleText = state.visibleText,
        thinkingText = state.thinkingText,
        steps = state.steps,
        emitProgress = { phase, label -> state.emit(phase, label) },
    )
    if (turnOutcome.errorMessage != null) {
        return TurnStep.Failed(turnOutcome.errorMessage)
    }
    appendAssistantTurn(conversation, turnOutcome)
    if (turnOutcome.toolCalls.isNotEmpty()) {
        return TurnStep.ToolCalls(turnOutcome.toolCalls)
    }
    if (turnOutcome.stopReason == "max_tokens" && allowTokenContinuation) {
        return TurnStep.ContinueTokens
    }
    return TurnStep.Completed
}
