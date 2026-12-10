package com.example.fcc.agent

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

internal suspend fun AgentOrchestratorEngine.runTurnSequence(
    initialMessages: List<JsonObject>,
    state: AgentRunState,
    conversationScopeOverride: String? = null,
): AgentProgressSnapshot {
    state.emit(AgentPhase.ANALYZING_TASK)
    val capabilities = terminalBridge.probeCapabilities()
    val systemPrompt = AgentSystemPromptBuilder.build(
        if (conversationScopeOverride == null) capabilities else capabilities.copy(conversationScope = conversationScopeOverride),
    )
    val titleContext = currentCoroutineContext()[ConversationTitleContext]
    val baseTools = LocalToolRegistry.buildAnthropicToolsSchema().let { tools ->
        if (titleContext == null) tools else JsonArray(tools + conversationTitleSchema())
    }
    val workspaceTools = if (terminalBridge.agentInternalDir != null)
        baseTools + agentSubagentSchema() else baseTools
    val conversation = initialMessages.toMutableList()
    var maxTokensContinuations = 0
    var turn = 0
    var previousTitleOnly = false
    val loopGuard = AgentLoopGuard()
    val attemptedTools = mutableSetOf<Pair<String, JsonObject>>()
    var repairNext = false
    var requestedFinal = false
    var intermediateContinuations = 0
    val turnBudget = AgentWorkWindow(maxAgentTurns)
    val successfulCalls = mutableSetOf<Pair<String, JsonObject>>()

    fun renewIfNeeded() {
        if (turnBudget.renew(turn, successfulCalls.size))
            logBuffer.info("Agent", "Janela de execução renovada após progresso confirmado.")
    }

    while (turn < turnBudget.limit) {
        throwIfTurnCancelled()
        turn++
        if (turn > 1 && !previousTitleOnly) state.emit(AgentPhase.CONTINUING_TASK)
        previousTitleOnly = false

        val memoryTools = toolExecutor.projectMemorySchemas()
        if (memoryTools.isEmpty()) {
            val safe = withoutProjectMemoryTools(conversation)
            if (safe !== conversation) {
                conversation.clear()
                conversation.addAll(safe)
            }
        }
        val toolsSchema = JsonArray(workspaceTools + memoryTools)
        val repairing = repairNext
        repairNext = false
        val titleInstruction = titleContext?.let { context ->
            context.instructionForTurn(turn, repairing, toolExecutor.secretRedactor.snapshot()(context.currentTitle.orEmpty()))
        }
        val step = runSingleAgentTurn(conversation, systemPrompt, toolsSchema, state,
            maxTokensContinuations < 2, deepSeekToolFormatRepair = repairing,
            titleInstruction = titleInstruction)
        renewIfNeeded()
        when (step) {
            is TurnStep.Failed -> return state.emit(
                phase = AgentPhase.FAILED,
                label = AgentPhase.FAILED.defaultLabel,
                finished = true,
                error = step.error,
            )
            is TurnStep.ToolCalls -> {
                val signatures = step.calls.map { it.toolRepairSignature() }
                if (repairing && (signatures.size != 1 || signatures.any { it in attemptedTools })) {
                    return state.emit(AgentPhase.FAILED, finished = true, error = DEEPSEEK_TOOL_FORMAT_FAILURE)
                }
                attemptedTools += signatures
                if (loopGuard.isRepeated(step.calls)) {
                    val message = "Chamadas de ferramenta repetidas sem progresso. Execução interrompida."
                    state.steps.indices.forEach { index ->
                        if (state.steps[index].status == AgentStepStatus.RUNNING)
                            state.steps[index] = state.steps[index].copy(status = AgentStepStatus.ERROR, detail = message)
                    }
                    return state.emit(AgentPhase.FAILED, finished = true, error = message)
                }
                previousTitleOnly = step.calls.all { it.name == CONVERSATION_TITLE_TOOL }
                executeToolCalls(conversation, step.calls, state)
                step.calls.forEach { call ->
                    if (state.steps.any { it.id == call.stepId && it.status == AgentStepStatus.DONE })
                        successfulCalls += call.toolRepairSignature()
                }
                maxTokensContinuations = 0
                intermediateContinuations = 0
                requestedFinal = false
            }
            TurnStep.RepairDeepSeekToolFormat -> {
                if (repairing || turn >= turnBudget.limit) {
                    return state.emit(AgentPhase.FAILED, finished = true, error = DEEPSEEK_TOOL_FORMAT_FAILURE)
                }
                repairNext = true
                appendDeepSeekToolFormatRepair(conversation)
            }
            TurnStep.FinishWorkOnly -> {
                if (repairing || requestedFinal || turn >= turnBudget.limit) {
                    return state.emit(AgentPhase.FAILED, finished = true,
                        error = "O modelo não entregou a resposta depois da análise. Tente novamente.")
                }
                requestedFinal = true
                appendContinuationPrompt(conversation, forceFinal = true)
                state.checkpoint(conversation)
            }
            TurnStep.ContinueWork -> {
                if (repairing || intermediateContinuations >= 3) {
                    return state.emit(AgentPhase.FAILED, finished = true,
                        error = "O modelo não concluiu o trabalho após as tentativas de retomada.")
                }
                intermediateContinuations++
                appendContinuationPrompt(conversation, forceFinal = true, pendingPublicFoci = state.pendingPublicFoci)
                state.checkpoint(conversation)
            }
            is TurnStep.ContinueTokens -> {
                if (repairing) return state.emit(AgentPhase.FAILED, finished = true, error = DEEPSEEK_TOOL_FORMAT_FAILURE)
                maxTokensContinuations++
                appendContinuationPrompt(conversation, forceFinal = step.internalWork, pendingPublicFoci = state.pendingPublicFoci)
                state.checkpoint(conversation)
            }
            TurnStep.Completed -> {
                if (repairing) return state.emit(AgentPhase.FAILED, finished = true, error = DEEPSEEK_TOOL_FORMAT_FAILURE)
                state.checkpointCompleted(conversation)
                appendCompletedFallback(state)
                return state.emit(
                    phase = AgentPhase.COMPLETED,
                    label = AgentPhase.COMPLETED.defaultLabel,
                    finished = true,
                )
            }
        }
        renewIfNeeded()
    }

    appendMaxTurnsFallback(state)
    return state.emit(
        phase = AgentPhase.FAILED,
        finished = true,
        error = "O limite de etapas foi atingido; o trabalho pode estar incompleto.",
    )
}
