package com.example.fcc.agent

internal fun StreamAccumulator.flushPublicActivityText(): Boolean =
    publicActivityParser.finish(::appendVisibleText, ::reportPublicActivity,
        ::updatePublicActivity, { finishPublicActivity() }, ::appendWorkNotes)

internal fun StreamAccumulator.reportPublicActivity(raw: String) {
    val title = toolExecutor.secretRedactor.redact(raw).trim().take(140)
    if (title.isBlank()) return
    if (activePublicActivityId != null && activePublicActivityId == nativePublicActivityId) {
        nativePublicActivityId = null
        updatePublicActivity(title)
        return
    }
    if (steps.lastOrNull()?.let { it.id == activePublicActivityId && it.title == title } == true) return
    finishPublicActivity()
    val step = AgentStepRecord(
        title = title, toolName = "progress_note", textOffset = visibleText.length,
    )
    steps += step
    activePublicActivityId = step.id
    emitProgress(AgentPhase.PLANNING_STEP, title)
}

internal fun StreamAccumulator.reportNativePublicActivity(raw: String, complete: Boolean = true) {
    val title = nativePublicActivityTitle(raw, complete)
    if (title.isBlank()) return
    if (activePublicActivityId == null) {
        reportPublicActivity(title)
        nativePublicActivityId = activePublicActivityId
    } else if (activePublicActivityId == nativePublicActivityId) {
        updatePublicActivity(title)
    }
}

internal fun StreamAccumulator.updatePublicActivity(raw: String) {
    val id = activePublicActivityId ?: return
    val title = toolExecutor.secretRedactor.redact(raw).trim().take(140)
    val index = steps.indexOfFirst { it.id == id && it.status == AgentStepStatus.RUNNING }
    if (title.isBlank() || index < 0 || steps[index].title == title) return
    steps[index] = steps[index].copy(title = title)
    emitProgress(AgentPhase.PLANNING_STEP, title)
}

internal fun StreamAccumulator.appendWorkNotes(chunk: String) {
    if (chunk.isEmpty()) return
    turnWorkNotes.append(chunk)
    publishDelta(AgentPhase.PLANNING_STEP, turnWorkNotes.length)
}

internal fun StreamAccumulator.finishPublicActivity(interrupted: Boolean = errorMessage != null) {
    val id = activePublicActivityId ?: return
    activePublicActivityId = null
    nativePublicActivityId = null
    val index = steps.indexOfFirst { it.id == id }
    if (index >= 0) steps[index] = steps[index].copy(
        status = if (interrupted) AgentStepStatus.ERROR else AgentStepStatus.DONE,
    )
}
