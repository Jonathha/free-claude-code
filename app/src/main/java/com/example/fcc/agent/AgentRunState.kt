package com.example.fcc.agent

internal class AgentRunState(
    private val onProgress: (AgentProgressSnapshot) -> Unit,
    private val saveTranscript: (List<kotlinx.serialization.json.JsonObject>, Set<String>) -> Unit = { _, _ -> },
    private val saveArchive: (List<kotlinx.serialization.json.JsonObject>) -> Unit = {},
    private val saveActivity: (AgentActivityDetail) -> String? = { null },
    private val saveCompletedTranscript: (List<kotlinx.serialization.json.JsonObject>, Set<String>) -> Unit = { _, _ -> },
) {
    var hasInvestigationResult = false
    var literalUserRequest: kotlinx.serialization.json.JsonObject? = null
    val completedToolIds = mutableSetOf<String>()
    fun recordActivity(detail: AgentActivityDetail) = saveActivity(detail)
    fun checkpoint(messages: List<kotlinx.serialization.json.JsonObject>) =
        saveTranscript(withoutProjectMemoryTools(messages), completedToolIds)
    fun checkpointCompleted(messages: List<kotlinx.serialization.json.JsonObject>) {
        val safe = withoutProjectMemoryTools(messages)
        saveTranscript(safe, completedToolIds)
        saveCompletedTranscript(safe, completedToolIds)
    }
    fun archive(messages: List<kotlinx.serialization.json.JsonObject>) = saveArchive(withoutProjectMemoryTools(messages))
    val publicActivityCarry = DeepSeekPublicActivityCarry()
    val visibleText = StringBuilder()
    val thinkingText = StringBuilder()
    val steps = mutableListOf<AgentStepRecord>()
    val previews = mutableListOf<PreviewArtifactRecord>()

    fun emit(
        phase: AgentPhase,
        label: String = phase.defaultLabel,
        finished: Boolean = false,
        error: String? = null,
    ): AgentProgressSnapshot {
        val snap = AgentProgressSnapshot(
            text = visibleText.toString(),
            thinking = thinkingText.toString(),
            phase = phase,
            phaseLabel = label,
            steps = steps.toList(),
            previewArtifacts = previews.toList(),
            isFinished = finished,
            isError = error != null,
            errorMessage = error,
        )
        onProgress(snap)
        return snap
    }
}
