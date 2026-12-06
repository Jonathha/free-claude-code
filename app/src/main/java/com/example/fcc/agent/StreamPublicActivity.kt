package com.example.fcc.agent

internal fun StreamAccumulator.flushPublicActivityText() {
    publicActivityParser.finish({ appendVisibleText(it) }, { reportPublicActivity(it) })
}

internal fun StreamAccumulator.reportPublicActivity(raw: String) {
    val title = toolExecutor.secretRedactor.redact(raw).trim().take(140)
    if (title.isBlank()) return
    if (steps.lastOrNull()?.let { it.id == activePublicActivityId && it.title == title } == true) return
    finishPublicActivity()
    val step = AgentStepRecord(
        title = title, toolName = "progress_note", textOffset = visibleText.length,
    )
    steps += step
    activePublicActivityId = step.id
    emitProgress(AgentPhase.PLANNING_STEP, title)
}

internal fun StreamAccumulator.finishPublicActivity(interrupted: Boolean = errorMessage != null) {
    val id = activePublicActivityId ?: return
    activePublicActivityId = null
    val index = steps.indexOfFirst { it.id == id }
    if (index >= 0) steps[index] = steps[index].copy(
        status = if (interrupted) AgentStepStatus.ERROR else AgentStepStatus.DONE,
    )
}
