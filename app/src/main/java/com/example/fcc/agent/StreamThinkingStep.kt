package com.example.fcc.agent

internal fun StreamAccumulator.finishThinkingStep(block: StreamActiveBlock) {
    val idx = steps.indexOfFirst { it.id == block.stepId }
    if (idx < 0) return
    val text = toolExecutor.secretRedactor.redact(block.buffer.toString()).trim()
    val excerpt = text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty().take(160)
    steps[idx] = steps[idx].copy(
        title = excerpt.ifBlank { "Análise concluída" },
        status = if (errorMessage == null) AgentStepStatus.DONE else AgentStepStatus.ERROR,
        resultDetail = text.take(4_000),
    )
}
