package com.example.fcc.agent

internal fun StreamAccumulator.flushPublicActivityText(): Boolean =
    publicActivityParser.finish(::appendVisibleText, ::reportPublicActivity,
        ::updatePublicActivity, { finishPublicActivity() }, ::appendWorkNotes)

internal fun StreamAccumulator.reportPublicActivity(raw: String) {
    val title = parseResearchCitations(toolExecutor.secretRedactor.redact(raw)).text.trim().take(140)
    if (title.isBlank()) return
    if (steps.lastOrNull()?.let { it.id == activePublicActivityId && it.title == title } == true) {
        nativePublicActivityId = null
        return
    }
    finishPublicActivity()
    val step = AgentStepRecord(
        title = title, toolName = "progress_note", textOffset = visibleText.length,
    )
    steps += step
    activePublicActivityId = step.id
    emitProgress(AgentPhase.PLANNING_STEP, title)
}

internal fun StreamAccumulator.reportNativePublicActivity(block: StreamActiveBlock, complete: Boolean = true) {
    // Do not reinterpret an explicitly model-authored stage using provider summary text.
    if (activePublicActivityId != null && activePublicActivityId != nativePublicActivityId) return
    val raw = block.buffer.toString()
    val headings = nativePublicActivityHeadings(raw, complete)
    if (headings.isNotEmpty()) {
        for (index in block.nativeHeadingCount until headings.size) {
            val title = headings[index]
            if (index == 0 && activePublicActivityId != null) updatePublicActivity(title)
            else reportPublicActivity(title)
            nativePublicActivityId = activePublicActivityId
        }
        block.nativeHeadingCount = headings.size
    } else if (activePublicActivityId == null) {
        val title = nativePublicActivityTitle(raw, complete)
        if (title.isBlank()) return
        reportPublicActivity(title)
        nativePublicActivityId = activePublicActivityId
    }
}

internal fun StreamAccumulator.updatePublicActivity(raw: String) {
    val id = activePublicActivityId ?: return
    val title = parseResearchCitations(toolExecutor.secretRedactor.redact(raw)).text.trim().take(140)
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

internal fun StreamAccumulator.finishPublicActivity(interrupted: Boolean = errorMessage != null ||
    (nativePublicActivityId == null && publicActivityParser.hasOpenPendingFocus),
) {
    val id = activePublicActivityId ?: return
    activePublicActivityId = null
    nativePublicActivityId = null
    val index = steps.indexOfFirst { it.id == id }
    if (index >= 0) steps[index] = steps[index].copy(
        status = if (interrupted) AgentStepStatus.ERROR else AgentStepStatus.DONE,
    )
}
