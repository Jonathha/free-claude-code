package com.example.fcc.agent

import com.example.fcc.model.FccConfig
import com.example.fcc.proxy.ProxyLogBuffer
import com.example.fcc.proxy.WireTranslators
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

data class AgentProgressSnapshot(
    val text: String,
    val thinking: String,
    val phase: AgentPhase,
    val phaseLabel: String,
    val steps: List<AgentStepRecord>,
    val previewArtifacts: List<PreviewArtifactRecord>,
    val isFinished: Boolean = false,
    val isError: Boolean = false,
    val errorMessage: String? = null,
)

class AgentOrchestrator(
    private val terminalBridge: AgentTerminalBridge,
    private val toolExecutor: LocalToolExecutor,
    private val logBuffer: ProxyLogBuffer,
    private val configProvider: () -> FccConfig,
    private val endpointUrlProvider: () -> String,
    private val httpClient: OkHttpClient,
    private val maxAgentTurns: Int = 12,
    private val maxEstimatedContextTokens: Int = 26_000,
) {
    private val activeCallRef = AtomicReference<Call?>(null)
    private val cancelledFlag = AtomicBoolean(false)

    fun cancelActiveRun() {
        cancelledFlag.set(true)
        activeCallRef.getAndSet(null)?.let { call ->
            runCatching { call.cancel() }
        }
        terminalBridge.cancelActiveExecution()
    }

    suspend fun runTurn(
        initialMessages: List<JsonObject>,
        onProgress: (AgentProgressSnapshot) -> Unit,
    ): AgentProgressSnapshot = withContext(Dispatchers.IO) {
        cancelledFlag.set(false)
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

        try {
            emit(AgentPhase.ANALYZING_TASK)
            val capabilities = terminalBridge.probeCapabilities()
            val systemPrompt = AgentSystemPromptBuilder.build(capabilities)
            val toolsSchema = LocalToolRegistry.buildAnthropicToolsSchema()

            val conversation = initialMessages.toMutableList()
            var maxTokensContinuations = 0
            var turn = 0

            while (turn < maxAgentTurns) {
                if (!currentCoroutineContext().isActive || cancelledFlag.get()) {
                    throw CancellationException("Execução cancelada pelo usuário")
                }
                turn++

                if (turn > 1) {
                    emit(AgentPhase.CONTINUING_TASK)
                }

                val compactedConversation = compactConversationIfNeeded(
                    systemPrompt = systemPrompt,
                    toolsSchema = toolsSchema,
                    messages = conversation,
                    maxTokensBudget = maxEstimatedContextTokens,
                )

                val cfg = configProvider()
                val requestPayload = buildJsonObject {
                    put("model", cfg.model)
                    put("max_tokens", 8192)
                    put("stream", true)
                    put("system", systemPrompt)
                    put("tools", toolsSchema)
                    put("messages", JsonArray(compactedConversation))
                }

                val turnOutcome = streamSingleModelCall(
                    cfg = cfg,
                    payload = requestPayload,
                    visibleText = visibleText,
                    thinkingText = thinkingText,
                    steps = steps,
                    emitProgress = { phase, label -> emit(phase, label) },
                )

                if (turnOutcome.errorMessage != null) {
                    return@withContext emit(
                        phase = AgentPhase.FAILED,
                        label = AgentPhase.FAILED.defaultLabel,
                        finished = true,
                        error = turnOutcome.errorMessage,
                    )
                }

                // Append assistant response to working conversation for multi-step continuity
                val assistantBlocks = buildAssistantContentBlocks(
                    text = turnOutcome.turnText,
                    thinking = turnOutcome.turnThinking,
                    toolCalls = turnOutcome.toolCalls,
                )
                if (assistantBlocks.isNotEmpty()) {
                    conversation += buildJsonObject {
                        put("role", "assistant")
                        put("content", assistantBlocks)
                    }
                }

                if (turnOutcome.toolCalls.isNotEmpty()) {
                    val toolResultBlocks = mutableListOf<JsonObject>()
                    for (toolCall in turnOutcome.toolCalls) {
                        if (!currentCoroutineContext().isActive || cancelledFlag.get()) {
                            throw CancellationException("Execução cancelada pelo usuário")
                        }
                        val (pendingTitle, pendingDetail, iconKind) = toolExecutor.describePendingStep(
                            toolName = toolCall.name,
                            args = toolCall.input,
                        )
                        val existingIdx = steps.indexOfFirst { it.id == toolCall.stepId }
                        val runningStep = AgentStepRecord(
                            id = toolCall.stepId,
                            title = pendingTitle,
                            detail = pendingDetail,
                            toolName = toolCall.name,
                            status = AgentStepStatus.RUNNING,
                            iconKind = iconKind,
                        )
                        if (existingIdx >= 0) {
                            steps[existingIdx] = runningStep
                        } else {
                            steps += runningStep
                        }
                        emit(AgentPhase.EXECUTING_TOOLS, pendingTitle)

                        val execResult = toolExecutor.execute(toolCall.name, toolCall.input)
                        val finishedStep = runningStep.copy(
                            title = execResult.stepTitle,
                            detail = execResult.stepDetail,
                            status = if (execResult.ok) AgentStepStatus.DONE else AgentStepStatus.ERROR,
                        )
                        val updatedIdx = steps.indexOfFirst { it.id == toolCall.stepId }
                        if (updatedIdx >= 0) {
                            steps[updatedIdx] = finishedStep
                        } else {
                            steps += finishedStep
                        }
                        execResult.previewArtifact?.let { artifact ->
                            previews.removeAll { it.filePath == artifact.filePath }
                            previews += artifact
                        }
                        emit(AgentPhase.ANALYZING_RESULTS, execResult.stepTitle)

                        toolResultBlocks += buildJsonObject {
                            put("type", "tool_result")
                            put("tool_use_id", toolCall.id)
                            put("content", execResult.output)
                            if (execResult.isError) {
                                put("is_error", true)
                            }
                        }
                    }

                    conversation += buildJsonObject {
                        put("role", "user")
                        put("content", JsonArray(toolResultBlocks))
                    }
                    continue
                }

                if (turnOutcome.stopReason == "max_tokens" && maxTokensContinuations < 2) {
                    maxTokensContinuations++
                    conversation += buildJsonObject {
                        put("role", "user")
                        put("content", buildJsonArray {
                            add(buildJsonObject {
                                put("type", "text")
                                put("text", "Continue exatamente de onde parou, sem repetir o trecho já enviado.")
                            })
                        })
                    }
                    continue
                }

                // Completed cleanly
                if (visibleText.isBlank() && previews.isNotEmpty()) {
                    visibleText.append("Prévia criada e disponível para visualização.")
                } else if (visibleText.isBlank()) {
                    visibleText.append("(Sem conteúdo retornado)")
                }
                return@withContext emit(
                    phase = AgentPhase.COMPLETED,
                    label = AgentPhase.COMPLETED.defaultLabel,
                    finished = true,
                )
            }

            // Reached max agent turns cleanly: summarize current output without failing harshly
            if (visibleText.isBlank()) {
                visibleText.append("Concluí as etapas locais executadas até aqui.")
            }
            emit(
                phase = AgentPhase.COMPLETED,
                label = AgentPhase.COMPLETED.defaultLabel,
                finished = true,
            )
        } catch (ce: CancellationException) {
            steps.indices.forEach { idx ->
                if (steps[idx].status == AgentStepStatus.RUNNING) {
                    steps[idx] = steps[idx].copy(status = AgentStepStatus.ERROR, detail = "Interrompido")
                }
            }
            if (visibleText.isBlank()) {
                visibleText.append("Geração interrompida.")
            }
            emit(
                phase = AgentPhase.CANCELLED,
                label = AgentPhase.CANCELLED.defaultLabel,
                finished = true,
            )
        } catch (err: Exception) {
            logBuffer.error("Agent", "Erro no loop do agente: ${err.message ?: err.javaClass.simpleName}")
            val canceled = cancelledFlag.get() || !currentCoroutineContext().isActive
            if (canceled) {
                if (visibleText.isBlank()) visibleText.append("Geração interrompida.")
                emit(AgentPhase.CANCELLED, AgentPhase.CANCELLED.defaultLabel, finished = true)
            } else {
                emit(
                    phase = AgentPhase.FAILED,
                    label = AgentPhase.FAILED.defaultLabel,
                    finished = true,
                    error = err.message ?: "Falha ao executar solicitação com o provedor.",
                )
            }
        } finally {
            activeCallRef.set(null)
        }
    }

    private data class ParsedToolCall(
        val id: String,
        val name: String,
        val input: JsonObject,
        val stepId: String,
    )

    private data class StreamTurnOutcome(
        val turnText: String,
        val turnThinking: String,
        val toolCalls: List<ParsedToolCall>,
        val stopReason: String,
        val errorMessage: String? = null,
    )

    private suspend fun streamSingleModelCall(
        cfg: FccConfig,
        payload: JsonObject,
        visibleText: StringBuilder,
        thinkingText: StringBuilder,
        steps: MutableList<AgentStepRecord>,
        emitProgress: (AgentPhase, String) -> Unit,
    ): StreamTurnOutcome {
        val url = endpointUrlProvider()
        val reqBuilder = Request.Builder()
            .url(url)
            .header("content-type", "application/json")
            .header("anthropic-version", "2023-06-01")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))

        if (cfg.proxyAuthEnabled && cfg.proxyAuthToken.isNotBlank()) {
            reqBuilder.header("x-api-key", cfg.proxyAuthToken)
            reqBuilder.header("Authorization", "Bearer ${cfg.proxyAuthToken}")
        }

        val request = reqBuilder.build()
        var lastError: String? = null
        val maxRetries = 2

        for (attempt in 0..maxRetries) {
            if (!currentCoroutineContext().isActive || cancelledFlag.get()) {
                throw CancellationException("Execução cancelada")
            }

            val turnTextBuf = StringBuilder()
            val turnThinkBuf = StringBuilder()
            val toolCalls = mutableListOf<ParsedToolCall>()
            var stopReason = "end_turn"
            var separatedParagraphForTurn = false

            val call = httpClient.newCall(request)
            activeCallRef.set(call)

            try {
                call.execute().use { resp ->
                    if (!resp.isSuccessful) {
                        val errBody = resp.body?.string().orEmpty()
                        val parsedErr = parseProviderError(errBody)
                        if ((resp.code == 429 || resp.code == 503) && attempt < maxRetries) {
                            lastError = parsedErr ?: "HTTP ${resp.code}"
                            // Backoff invisibly on transient rate limits
                            delay(700L * (attempt + 1))
                            return@use
                        }
                        val readable = parsedErr?.takeIf { it.isNotBlank() }
                            ?: "Não foi possível obter resposta (HTTP ${resp.code}). Verifique o provedor conectado."
                        return StreamTurnOutcome("", "", emptyList(), "error", readable)
                    }

                    val source = resp.body?.source()
                        ?: return StreamTurnOutcome("", "", emptyList(), "error", "Resposta vazia do servidor local.")

                    data class ActiveBlock(
                        val type: String,
                        val id: String,
                        val name: String,
                        val stepId: String,
                        val buffer: StringBuilder = StringBuilder(),
                    )

                    val activeBlocks = mutableMapOf<Int, ActiveBlock>()
                    var lastFlushMs = 0L

                    while (currentCoroutineContext().isActive && !cancelledFlag.get() && !source.exhausted()) {
                        val line = source.readUtf8Line() ?: break
                        if (!line.startsWith("data:")) continue
                        val rawData = line.removePrefix("data:").trim()
                        if (rawData.isBlank() || rawData == "[DONE]") continue

                        val evt = runCatching { WireTranslators.parseObject(rawData) }.getOrNull() ?: continue
                        when (evt["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
                            "content_block_start" -> {
                                val index = evt["index"]?.jsonPrimitiveOrNull()?.contentOrNull?.toIntOrNull() ?: 0
                                val block = evt["content_block"] as? JsonObject ?: continue
                                val blockType = block["type"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "text"
                                when (blockType) {
                                    "tool_use" -> {
                                        val toolId = block["id"]?.jsonPrimitiveOrNull()?.contentOrNull
                                            ?.takeIf { it.isNotBlank() }
                                            ?: "toolu_${UUID.randomUUID().toString().take(10)}"
                                        val toolName = block["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool"
                                        val stepId = UUID.randomUUID().toString()
                                        val initialInput = block["input"] as? JsonObject
                                        val blockAcc = ActiveBlock(
                                            type = "tool_use",
                                            id = toolId,
                                            name = toolName,
                                            stepId = stepId,
                                        )
                                        if (initialInput != null && initialInput.isNotEmpty()) {
                                            blockAcc.buffer.append(initialInput.toString())
                                        }
                                        activeBlocks[index] = blockAcc

                                        val (title, detail, iconKind) = toolExecutor.describePendingStep(
                                            toolName,
                                            initialInput ?: JsonObject(emptyMap()),
                                        )
                                        steps += AgentStepRecord(
                                            id = stepId,
                                            title = title,
                                            detail = detail,
                                            toolName = toolName,
                                            status = AgentStepStatus.RUNNING,
                                            iconKind = iconKind,
                                        )
                                        emitProgress(AgentPhase.PLANNING_STEP, title)
                                    }
                                    "thinking" -> {
                                        activeBlocks[index] = ActiveBlock("thinking", "", "", "")
                                    }
                                    else -> {
                                        activeBlocks[index] = ActiveBlock("text", "", "", "")
                                    }
                                }
                            }

                            "content_block_delta" -> {
                                val index = evt["index"]?.jsonPrimitiveOrNull()?.contentOrNull?.toIntOrNull() ?: 0
                                val delta = evt["delta"] as? JsonObject ?: continue
                                when (delta["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
                                    "text_delta" -> {
                                        val chunk = delta["text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                                        if (chunk.isNotEmpty()) {
                                            if (!separatedParagraphForTurn && visibleText.isNotEmpty()) {
                                                val tail = visibleText.takeLast(2).toString()
                                                if (!tail.endsWith("\n\n") && !chunk.startsWith("\n")) {
                                                    visibleText.append(if (tail.endsWith("\n")) "\n" else "\n\n")
                                                }
                                            }
                                            separatedParagraphForTurn = true
                                            turnTextBuf.append(chunk)
                                            visibleText.append(chunk)
                                            val now = System.currentTimeMillis()
                                            if (now - lastFlushMs >= 24L || visibleText.length <= 28) {
                                                lastFlushMs = now
                                                emitProgress(AgentPhase.STREAMING_FINAL, AgentPhase.STREAMING_FINAL.defaultLabel)
                                            }
                                        }
                                    }

                                    "thinking_delta" -> {
                                        val chunk = delta["thinking"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                                        if (chunk.isNotEmpty()) {
                                            turnThinkBuf.append(chunk)
                                            thinkingText.append(chunk)
                                            val now = System.currentTimeMillis()
                                            if (now - lastFlushMs >= 45L) {
                                                lastFlushMs = now
                                                emitProgress(AgentPhase.PLANNING_STEP, AgentPhase.PLANNING_STEP.defaultLabel)
                                            }
                                        }
                                    }

                                    "input_json_delta" -> {
                                        val partial = delta["partial_json"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                                        if (partial.isNotEmpty()) {
                                            activeBlocks[index]?.buffer?.append(partial)
                                        }
                                    }
                                }
                            }

                            "content_block_stop" -> {
                                val index = evt["index"]?.jsonPrimitiveOrNull()?.contentOrNull?.toIntOrNull() ?: 0
                                val finished = activeBlocks.remove(index)
                                if (finished != null && finished.type == "tool_use") {
                                    val rawJson = finished.buffer.toString().trim()
                                    val parsedArgs = if (rawJson.isBlank()) {
                                        JsonObject(emptyMap())
                                    } else {
                                        runCatching { WireTranslators.parseObject(rawJson) }
                                            .getOrElse { JsonObject(emptyMap()) }
                                    }
                                    val (title, detail, iconKind) = toolExecutor.describePendingStep(finished.name, parsedArgs)
                                    val idx = steps.indexOfFirst { it.id == finished.stepId }
                                    if (idx >= 0) {
                                        steps[idx] = steps[idx].copy(
                                            title = title,
                                            detail = detail,
                                            iconKind = iconKind,
                                        )
                                    }
                                    toolCalls += ParsedToolCall(
                                        id = finished.id,
                                        name = finished.name,
                                        input = parsedArgs,
                                        stepId = finished.stepId,
                                    )
                                }
                            }

                            "message_delta" -> {
                                val delta = evt["delta"] as? JsonObject
                                delta?.get("stop_reason")?.jsonPrimitiveOrNull()?.contentOrNull?.let { sr ->
                                    if (sr.isNotBlank()) stopReason = sr
                                }
                            }

                            "error" -> {
                                val errMsg = (evt["error"] as? JsonObject)?.get("message")?.jsonPrimitiveOrNull()?.contentOrNull
                                    ?: "Erro no streaming do provedor."
                                return StreamTurnOutcome(
                                    turnText = turnTextBuf.toString(),
                                    turnThinking = turnThinkBuf.toString(),
                                    toolCalls = emptyList(),
                                    stopReason = "error",
                                    errorMessage = errMsg,
                                )
                            }
                        }
                    }

                    // Flush any tool block that did not receive content_block_stop
                    activeBlocks.values.filter { it.type == "tool_use" }.forEach { unfinished ->
                        val rawJson = unfinished.buffer.toString().trim()
                        val parsedArgs = if (rawJson.isBlank()) {
                            JsonObject(emptyMap())
                        } else {
                            runCatching { WireTranslators.parseObject(rawJson) }.getOrElse { JsonObject(emptyMap()) }
                        }
                        toolCalls += ParsedToolCall(
                            id = unfinished.id,
                            name = unfinished.name,
                            input = parsedArgs,
                            stepId = unfinished.stepId,
                        )
                    }

                    emitProgress(AgentPhase.STREAMING_FINAL, AgentPhase.STREAMING_FINAL.defaultLabel)
                    return StreamTurnOutcome(
                        turnText = turnTextBuf.toString(),
                        turnThinking = turnThinkBuf.toString(),
                        toolCalls = toolCalls,
                        stopReason = stopReason,
                    )
                }
            } catch (ioe: IOException) {
                if (cancelledFlag.get() || !currentCoroutineContext().isActive) {
                    throw CancellationException("Execução cancelada", ioe)
                }
                if (attempt < maxRetries) {
                    lastError = ioe.message
                    delay(600L * (attempt + 1))
                } else {
                    return StreamTurnOutcome(
                        turnText = "",
                        turnThinking = "",
                        toolCalls = emptyList(),
                        stopReason = "error",
                        errorMessage = ioe.message ?: "Falha de comunicação com o servidor local.",
                    )
                }
            } finally {
                activeCallRef.compareAndSet(call, null)
            }
        }

        return StreamTurnOutcome(
            turnText = "",
            turnThinking = "",
            toolCalls = emptyList(),
            stopReason = "error",
            errorMessage = lastError ?: "Tempo limite ou limite de requisições atingido.",
        )
    }

    private fun buildAssistantContentBlocks(
        text: String,
        thinking: String,
        toolCalls: List<ParsedToolCall>,
    ): JsonArray = buildJsonArray {
        if (thinking.isNotBlank()) {
            add(buildJsonObject {
                put("type", "thinking")
                put("thinking", thinking)
            })
        }
        if (text.isNotEmpty()) {
            add(buildJsonObject {
                put("type", "text")
                put("text", text)
            })
        }
        toolCalls.forEach { tc ->
            add(buildJsonObject {
                put("type", "tool_use")
                put("id", tc.id)
                put("name", tc.name)
                put("input", tc.input)
            })
        }
    }

    private fun compactConversationIfNeeded(
        systemPrompt: String,
        toolsSchema: JsonArray,
        messages: List<JsonObject>,
        maxTokensBudget: Int,
    ): List<JsonObject> {
        var current = messages.toMutableList()
        fun estimateTokens(list: List<JsonObject>): Int {
            val probe = buildJsonObject {
                put("system", systemPrompt)
                put("tools", toolsSchema)
                put("messages", JsonArray(list))
            }
            return WireTranslators.countAnthropicTokens(probe)
        }

        if (estimateTokens(current) <= maxTokensBudget) return current

        // First pass: compact older tool_result payloads (keep the most recent 4 messages untouched)
        val protectFromIndex = (current.size - 4).coerceAtLeast(1)
        for (i in 1 until protectFromIndex) {
            val msg = current[i]
            val content = msg["content"] as? JsonArray ?: continue
            var changed = false
            val compactedBlocks = content.map { blockEl ->
                val block = blockEl as? JsonObject ?: return@map blockEl
                if (block["type"]?.jsonPrimitiveOrNull()?.contentOrNull == "tool_result") {
                    val out = block["content"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                    if (out.length > 420) {
                        changed = true
                        buildJsonObject {
                            put("type", "tool_result")
                            block["tool_use_id"]?.let { put("tool_use_id", it) }
                            put("content", out.take(260) + "\n... [resultado anterior compactado: ${out.length} chars]")
                            block["is_error"]?.let { put("is_error", it) }
                        }
                    } else {
                        block
                    }
                } else {
                    block
                }
            }
            if (changed) {
                current[i] = buildJsonObject {
                    msg["role"]?.let { put("role", it) }
                    put("content", JsonArray(compactedBlocks))
                }
            }
        }

        if (estimateTokens(current) <= maxTokensBudget) return current

        // Second pass: drop oldest middle turns while keeping the very first user request and latest 4 turns
        while (current.size > 6 && estimateTokens(current) > maxTokensBudget) {
            current.removeAt(1)
        }
        return current
    }

    private fun parseProviderError(errBody: String): String? {
        if (errBody.isBlank()) return null
        return runCatching {
            val obj = WireTranslators.parseObject(errBody)
            (obj["error"] as? JsonObject)?.get("message")?.jsonPrimitiveOrNull()?.contentOrNull
                ?: obj["message"]?.jsonPrimitiveOrNull()?.contentOrNull
        }.getOrNull()
    }
}
