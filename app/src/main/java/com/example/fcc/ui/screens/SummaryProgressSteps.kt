package com.example.fcc.ui.screens

import com.example.fcc.ui.components.isSummaryNote
import com.example.fcc.agent.AgentStepRecord
import com.example.fcc.agent.AgentStepStatus

internal fun summaryProgressSteps(text: String, steps: List<AgentStepRecord>): List<AgentStepRecord> {
    val result = mutableListOf<AgentStepRecord>()
    var cursor = 0
    for (step in steps) {
        val offset = step.textOffset.coerceIn(cursor, text.length)
        if (!isSummaryNote(step)) {
            val note = text.substring(cursor, offset).trim()
            if (note.length in 1..240 && !note.contains('`') && !note.contains('\n') && !note.contains('\r')) {
                result += AgentStepRecord(
                    id = "progress:" + step.id,
                    title = note,
                    toolName = "progress_note",
                    status = AgentStepStatus.DONE,
                    timestampMs = step.timestampMs,
                    textOffset = cursor,
                )
            }
            cursor = offset
        }
        if (!isSummaryNote(step)) result += step
    }
    return result.ifEmpty { steps.takeLast(1) }
}
