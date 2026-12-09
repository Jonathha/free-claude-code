package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal class StreamAccumulator(
    val toolExecutor: LocalToolExecutor,
    val visibleText: StringBuilder,
    val thinkingText: StringBuilder,
    val steps: MutableList<AgentStepRecord>,
    val emitProgress: (AgentPhase, String) -> Unit,
    private val publicActivityCarry: DeepSeekPublicActivityCarry? = null,
    pendingPublicFoci: List<String> = emptyList(),
) {
    private var receivedMessageStart = false
    private var nativeResearch = JsonArray(emptyList())
    private var deepSeekPublicProgress = false
    internal val canCarryDeepSeekActivity: Boolean get() = deepSeekPublicProgress && publicActivityCarry != null
    val initialStepCount = steps.size
    val publicActivityParser = AgentPublicActivityParser(pendingPublicFoci) { title ->
        // Never carry a title containing a secret into a continuation instruction.
        toolExecutor.secretRedactor.redact(title) == title
    }
    var activePublicActivityId: String? = null
    var nativePublicActivityId: String? = null
    val nativeThinkingBlocks = mutableListOf<JsonObject>()
    val turnText = StringBuilder()
    val turnThinking = StringBuilder()
    val turnWorkNotes = StringBuilder()
    val turnProtocolText = StringBuilder()
    val toolCalls = mutableListOf<ParsedToolCall>()
    val activeBlocks = mutableMapOf<Int, StreamActiveBlock>()
    private var lastPublishedAt = 0L
    private var lastPublishedLength = 0
    private var lastPhase: AgentPhase? = null

    fun publishDelta(phase: AgentPhase, length: Int) {
        val now = System.nanoTime()
        val elapsed = now - lastPublishedAt
        if (phase == lastPhase && elapsed < 120_000_000L &&
            (length - lastPublishedLength < 48 || elapsed < 48_000_000L)
        ) return
        lastPhase = phase
        lastPublishedAt = now
        lastPublishedLength = length
        val activityLabel = if (phase == AgentPhase.PLANNING_STEP) {
            steps.lastOrNull { it.id == activePublicActivityId }?.title
        } else null
        emitProgress(phase, activityLabel ?: if (phase == AgentPhase.PLANNING_STEP) "Pensando" else phase.defaultLabel)
    }

    var separatedParagraphForTurn = false
    var stopReason = "end_turn"
    var errorMessage: String? = null

    fun handle(evt: JsonObject) {
        when (evt["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
            "message_start" -> if (!receivedMessageStart) {
                receivedMessageStart = true
                deepSeekPublicProgress = evt[DEEPSEEK_PUBLIC_PROGRESS_STREAM] == JsonPrimitive(true)
                activePublicActivityId = publicActivityCarry?.start(deepSeekPublicProgress, steps)
            }
            "fcc_research_sources" -> {
                (evt["sources"] as? JsonArray)?.let { nativeResearch = JsonArray(it.take(32)) }
            }
            "content_block_start" -> handleBlockStart(evt)
            "content_block_delta" -> handleBlockDelta(evt)
            "content_block_stop" -> handleBlockStop(evt)
            "message_delta" -> handleMessageDelta(evt)
            "error" -> {
                handleStreamError(evt)
                finishPublicActivity()
            }
        }
    }

    fun flushUnfinished() {
        activeBlocks.values.filter { it.type == "thinking" }.forEach { finishThinkingStep(it) }
        val incompleteWork = flushPublicActivityText()
        if (incompleteWork && stopReason != "max_tokens" && stopReason != DEEPSEEK_TOOL_FORMAT_REJECTED &&
            toolCalls.isEmpty() &&
            activeBlocks.values.none { it.type == "tool_use" } && errorMessage == null) {
            stopReason = "incomplete_work"
        }
        if (!receivedMessageStart) publicActivityCarry?.start(isDeepSeek = false, steps)
        val completeToolBoundary = stopReason == "tool_use" && errorMessage == null &&
            toolCalls.any { it.validationError == null } && activeBlocks.values.none { it.type == "tool_use" }
        if (publicActivityCarry?.hold(activePublicActivityId, deepSeekPublicProgress, completeToolBoundary) != true)
            finishPublicActivity()
        activeBlocks.values.filter { it.type == "tool_use" }.forEach { unfinished ->
            toolCalls += unfinished.toParsedToolCall(unfinished = true)
        }
    }

    fun toOutcome(): StreamTurnOutcome = StreamTurnOutcome(
        turnText = turnText.toString(),
        turnThinking = turnThinking.toString(),
        workNotes = toolExecutor.secretRedactor.redact(turnWorkNotes.toString()),
        nativeThinkingBlocks = nativeThinkingBlocks.toList(),
        protocolText = if (publicActivityParser.hasWorkProtocol)
            toolExecutor.secretRedactor.redact(turnProtocolText.toString()) else null,
        needsContinuation = publicActivityParser.needsContinuation || publicActivityParser.pendingPublicFoci.isNotEmpty(),
        pendingPublicFoci = publicActivityParser.pendingPublicFoci,
        toolCalls = if (errorMessage != null) emptyList() else toolCalls,
        stopReason = stopReason,
        errorMessage = errorMessage,
        nativeResearch = nativeResearch,
    )
}
