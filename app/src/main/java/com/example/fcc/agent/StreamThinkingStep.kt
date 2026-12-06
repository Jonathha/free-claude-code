package com.example.fcc.agent

internal fun StreamAccumulator.finishThinkingStep(block: StreamActiveBlock) {
    val idx = steps.indexOfFirst { it.id == block.stepId }
    if (idx < 0) return
    steps[idx] = steps[idx].copy(
        title = if (errorMessage == null) "Análise concluída" else "Análise interrompida",
        status = if (errorMessage == null) AgentStepStatus.DONE else AgentStepStatus.ERROR,
    )
}
