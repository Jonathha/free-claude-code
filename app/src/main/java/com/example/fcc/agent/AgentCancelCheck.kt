package com.example.fcc.agent

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive

internal suspend fun AgentOrchestratorEngine.throwIfTurnCancelled() {
    if (!currentCoroutineContext().isActive || cancelledFlag.get()) {
        throw CancellationException("Execução cancelada pelo usuário")
    }
}
