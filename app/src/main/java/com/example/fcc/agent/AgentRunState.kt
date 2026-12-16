package com.example.fcc.agent

internal class AgentRunState(
    private val onProgress: (AgentProgressSnapshot) -> Unit,
    private val saveTranscript: (List<kotlinx.serialization.json.JsonObject>, Set<String>) -> Unit = { _, _ -> },
    private val saveArchive: (List<kotlinx.serialization.json.JsonObject>) -> Unit = {},
    private val saveActivity: (AgentActivityDetail) -> String? = { null },
    private val saveCompletedTranscript: (List<kotlinx.serialization.json.JsonObject>, Set<String>) -> Unit = { _, _ -> },
) {
    var hasInvestigationResult = false
    var completedHistoryWriter: ((List<kotlinx.serialization.json.JsonObject>) -> Unit)? = null
    var literalUserRequest: kotlinx.serialization.json.JsonObject? = null
    val completedToolIds = mutableSetOf<String>()
    fun recordActivity(detail: AgentActivityDetail) = saveActivity(detail)
    fun checkpoint(messages: List<kotlinx.serialization.json.JsonObject>) =
        saveTranscript(withoutProjectMemoryTools(messages), completedToolIds)
    fun checkpointCompleted(messages: List<kotlinx.serialization.json.JsonObject>) {
        val safe = withoutProjectMemoryTools(messages)
        saveTranscript(safe, completedToolIds)
        saveCompletedTranscript(safe, completedToolIds)
        completedHistoryWriter?.invoke(safe)
    }
    fun archive(messages: List<kotlinx.serialization.json.JsonObject>) = saveArchive(withoutProjectMemoryTools(messages))
    val research = ResearchSourceRegistry()
    val publicActivityCarry = DeepSeekPublicActivityCarry()
    var pendingPublicFoci: List<String> = emptyList()
    val visibleText = StringBuilder()
    val thinkingText = StringBuilder()
    val steps = mutableListOf<AgentStepRecord>()
    val previews = mutableListOf<PreviewArtifactRecord>()
    private var previousRaw = ""
    private var previousIds = emptySet<String>()
    private var parsedText = parseResearchCitations("")
    private var previousThinking = ""
    private var parsedThinking = ""

    fun emit(
        phase: AgentPhase,
        label: String = phase.defaultLabel,
        finished: Boolean = false,
        error: String? = null,
    ): AgentProgressSnapshot {
        val sources = research.snapshot()
        val raw = if (previousRaw.contentEquals(visibleText)) previousRaw else visibleText.toString()
        val ids = if ('〔' in raw) buildSet { sources.forEach { add(it.id); addAll(it.alternateIds) } } else emptySet()
        if (raw !== previousRaw || ids != previousIds) {
            parsedText = parseResearchCitations(raw, ids)
            previousRaw = raw
            previousIds = ids
        }
        val parsed = parsedText
        if (!previousThinking.contentEquals(thinkingText)) {
            previousThinking = thinkingText.toString()
            parsedThinking = parseResearchCitations(previousThinking).text
        }
        val snap = AgentProgressSnapshot(
            text = parsed.text,
            thinking = parsedThinking,
            phase = phase,
            phaseLabel = label,
            steps = steps.map { step ->
                val offset = parsed.cleanOffset(step.textOffset)
                if (offset == step.textOffset) step else step.copy(textOffset = offset)
            },
            previewArtifacts = previews.toList(),
            isFinished = finished,
            isError = error != null,
            errorMessage = error?.let { parseResearchCitations(it).text },
            researchSources = sources,
            researchCitations = parsed.citations,
        )
        onProgress(snap)
        return snap
    }
}
