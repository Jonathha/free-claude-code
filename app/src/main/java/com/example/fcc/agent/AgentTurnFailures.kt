package com.example.fcc.agent

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive

internal fun AgentOrchestratorEngine.emitTurnCancelled(state: AgentRunState): AgentProgressSnapshot {
    state.steps.indices.forEach { idx ->
        if (state.steps[idx].status == AgentStepStatus.RUNNING) {
            state.steps[idx] = state.steps[idx].copy(status = AgentStepStatus.ERROR, detail = "Interrompido")
        }
    }
    if (state.visibleText.isBlank()) {
        state.visibleText.append("Geração interrompida.")
    }
    return state.emit(
        phase = AgentPhase.CANCELLED,
        label = AgentPhase.CANCELLED.defaultLabel,
        finished = true,
    )
}

internal suspend fun AgentOrchestratorEngine.emitTurnError(
    err: Exception,
    state: AgentRunState,
): AgentProgressSnapshot {
    logBuffer.error("Agent", "Erro no loop do agente: ${err.message ?: err.javaClass.simpleName}")
    val canceled = cancelledFlag.get() || !currentCoroutineContext().isActive
    if (canceled) {
        if (state.visibleText.isBlank()) state.visibleText.append("Geração interrompida.")
        return state.emit(AgentPhase.CANCELLED, AgentPhase.CANCELLED.defaultLabel, finished = true)
    }
    return state.emit(
        phase = AgentPhase.FAILED,
        label = AgentPhase.FAILED.defaultLabel,
        finished = true,
        error = err.message ?: "Falha ao executar solicitação com o provedor.",
    )
}
