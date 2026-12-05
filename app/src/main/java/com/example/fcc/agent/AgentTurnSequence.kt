package com.example.fcc.agent

import kotlinx.serialization.json.JsonObject

internal suspend fun AgentOrchestratorEngine.runTurnSequence(
    initialMessages: List<JsonObject>,
    state: AgentRunState,
): AgentProgressSnapshot {
    state.emit(AgentPhase.ANALYZING_TASK)
    val capabilities = terminalBridge.probeCapabilities()
    val systemPrompt = AgentSystemPromptBuilder.build(capabilities)
    val toolsSchema = LocalToolRegistry.buildAnthropicToolsSchema()
    val conversation = initialMessages.toMutableList()
    var maxTokensContinuations = 0
    var turn = 0

    while (turn < maxAgentTurns) {
        throwIfTurnCancelled()
        turn++
        if (turn > 1) state.emit(AgentPhase.CONTINUING_TASK)

        when (val step = runSingleAgentTurn(conversation, systemPrompt, toolsSchema, state, maxTokensContinuations < 2)) {
            is TurnStep.Failed -> return state.emit(
                phase = AgentPhase.FAILED,
                label = AgentPhase.FAILED.defaultLabel,
                finished = true,
                error = step.error,
            )
            is TurnStep.ToolCalls -> {
                executeToolCalls(conversation, step.calls, state)
                state.checkpoint(conversation)
            }
            TurnStep.ContinueTokens -> {
                maxTokensContinuations++
                appendContinuationPrompt(conversation)
                state.checkpoint(conversation)
            }
            TurnStep.Completed -> {
                state.checkpoint(conversation)
                appendCompletedFallback(state)
                return state.emit(
                    phase = AgentPhase.COMPLETED,
                    label = AgentPhase.COMPLETED.defaultLabel,
                    finished = true,
                )
            }
        }
    }

    appendMaxTurnsFallback(state)
    return state.emit(
        phase = AgentPhase.COMPLETED,
        label = AgentPhase.COMPLETED.defaultLabel,
        finished = true,
    )
}
