package com.example.fcc.proxy

import com.example.fcc.auth.DeepSeekWebTerminal
import com.example.fcc.auth.DeepSeekWebSearch
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.put
import java.util.UUID

internal class DeepSeekWebSseRelay(
    private val requestedModel: String,
    private val terminal: DeepSeekWebTerminal? = null,
    private val emitLine: suspend (String) -> Unit,
) {
    private val msgId = "msg_${UUID.randomUUID().toString().take(14)}"
    private val webSearch = DeepSeekWebSearch()
    private var blockIdx = -1
    private var activeKind: String? = null
    private var currentFragmentType = "RESPONSE"
    private var searchTriggered = false
    private var answerStarted = false
    private val fragmentTypes = mutableListOf<String>()
    private var started = false
    private var finished = false
    private var estimatedOutTokens = 0
    private var terminalFrame = terminal?.let { StringBuilder() }
    private var terminalFrameOpened = false

    var streamErrorMessage: String? = null
        private set

    val collectedText = StringBuilder()
    val collectedThinking = StringBuilder()

    /** Dados de busca independentes; não são enviados como deltas de texto. */
    internal fun searchMetadata(): DeepSeekWebSearch.Snapshot = webSearch.snapshot()

    /** Chamado uma vez quando o DeepSeek sinaliza o fim normal da resposta (FINISHED, [DONE] ou stop). */
    var onFinishedNormally: (() -> Unit)? = null

    suspend fun start() {
        if (started) return
        started = true
        emitLine("event: message_start\ndata: ${messageStartJson()}\n\n")
    }

    suspend fun onSseLine(rawLine: String): Boolean {
        if (finished) return false
        val line = rawLine.trim()
        val payload = when {
            line.startsWith("data:") -> line.removePrefix("data:").trim()
            line.startsWith("{") -> line
            else -> return true
        }
        if (payload.isEmpty()) return true
        if (payload == "[DONE]") {
            finish(allowTerminalCall = true)
            return false
        }
        val root = runCatching { WireTranslators.parseObject(payload) }.getOrNull() ?: return true

        extractStreamError(root)?.let { errMsg ->
            streamErrorMessage = errMsg
            return false
        }

        // OpenAI-style delta fallback
        val choices = root["choices"] as? JsonArray
        if (choices != null && choices.isNotEmpty()) {
            val delta = (choices.firstOrNull() as? JsonObject)?.get("delta") as? JsonObject
            if (delta != null) {
                delta["reasoning_content"]?.jsonPrimitiveOrNull()?.contentOrNull
                    ?.takeIf { it.isNotEmpty() }?.let { emitThinking(it) }
                delta["content"]?.jsonPrimitiveOrNull()?.contentOrNull
                    ?.takeIf { it.isNotEmpty() }?.let { emitText(it) }
            }
            val fr = (choices.firstOrNull() as? JsonObject)?.get("finish_reason")
                ?.jsonPrimitiveOrNull()?.contentOrNull
            if (fr != null) {
                finish(allowTerminalCall = fr == "stop")
                return false
            }
            return true
        }

        applyPatch(
            p = root["p"]?.jsonPrimitiveOrNull()?.contentOrNull,
            v = root["v"],
            rootKeys = root.keys,
        )
        return !finished
    }

    suspend fun finish(allowTerminalCall: Boolean = false) {
        if (finished) return
        finished = true
        if (allowTerminalCall && streamErrorMessage == null) onFinishedNormally?.invoke()
        if (!started) start()
        val pendingText = terminalFrame?.toString().orEmpty()
        terminalFrame = null
        val terminalArgs = if (allowTerminalCall) terminal?.parse(pendingText.trim()) else null
        if (terminalArgs == null && pendingText.isNotEmpty()) emitVisibleText(pendingText)
        if (activeKind != null && blockIdx >= 0) emitBlockStop()
        if (terminalArgs != null) emitTerminalCall(terminalArgs)
        val deltaJson = buildJsonObject {
            put("type", "message_delta")
            put("delta", buildJsonObject {
                put("stop_reason", if (terminalArgs != null) "tool_use" else "end_turn")
                put("stop_sequence", kotlinx.serialization.json.JsonNull)
            })
            put("usage", buildJsonObject { put("output_tokens", estimatedOutTokens) })
        }
        emitLine("event: message_delta\ndata: $deltaJson\n\n")
        emitLine("event: message_stop\ndata: {\"type\":\"message_stop\"}\n\n")
    }

    private fun extractStreamError(root: JsonObject): String? {
        val code = root["code"]?.jsonPrimitiveOrNull()?.intOrNull
        if (code != null && code != 0) {
            val msg = root["msg"]?.jsonPrimitiveOrNull()?.contentOrNull
                ?: root["message"]?.jsonPrimitiveOrNull()?.contentOrNull
                ?: "Erro DeepSeek Web (code $code)"
            return msg
        }
        val errObj = root["error"] as? JsonObject
        if (errObj != null) {
            return errObj["message"]?.jsonPrimitiveOrNull()?.contentOrNull
                ?: errObj["msg"]?.jsonPrimitiveOrNull()?.contentOrNull
                ?: errObj.toString()
        }
        return null
    }

    private suspend fun applyPatch(p: String?, v: JsonElement?, rootKeys: Set<String> = emptySet()) {
        if (v == null) return
        webSearch.capture(p, v)
        if (!searchTriggered && webSearch.snapshot().triggered == true) {
            searchTriggered = true
            answerStarted = false
        }
        val researchPath = p?.lowercase().orEmpty()
        if (listOf("search", "citation", "reference", "source", "web_fetch").any { it in researchPath }) {
            return
        }
        if ((p == "response" || p == null) && v is JsonArray) {
            for (el in v) {
                val obj = el as? JsonObject ?: continue
                applyPatch(
                    p = obj["p"]?.jsonPrimitiveOrNull()?.contentOrNull,
                    v = obj["v"],
                    rootKeys = obj.keys,
                )
            }
            return
        }
        if (p == "status" || p == "response/status") {
            if (v.jsonPrimitiveOrNull()?.contentOrNull == "FINISHED") {
                finish(allowTerminalCall = true)
            }
            return
        }
        if (p != null && p.endsWith("/type") && v is JsonPrimitive && v.isString) {
            currentFragmentType = v.content.uppercase()
            if (currentFragmentType == "RESPONSE") answerStarted = true
            return
        }
        if (v is JsonObject) {
            val resp = (v["response"] as? JsonObject) ?: v
            (resp["fragments"] as? JsonArray)?.let { frags ->
                handleFragmentsArray(frags)
                if (resp["status"]?.jsonPrimitiveOrNull()?.contentOrNull == "FINISHED") {
                    finish(allowTerminalCall = true)
                }
                return
            }
            val fragmentType = resp["type"]?.jsonPrimitiveOrNull()?.contentOrNull?.uppercase()
            val fragmentContent = resp["content"]?.jsonPrimitiveOrNull()?.contentOrNull
            if (fragmentType != null && fragmentContent != null) {
                currentFragmentType = fragmentType
                if (fragmentTypes.lastOrNull() != fragmentType) {
                    fragmentTypes += fragmentType
                }
                if (fragmentType == "RESPONSE") answerStarted = true
                if (fragmentContent.isNotEmpty()) emitFragmentContent(fragmentContent, fragmentType)
                if (resp["status"]?.jsonPrimitiveOrNull()?.contentOrNull == "FINISHED") {
                    finish(allowTerminalCall = true)
                }
                return
            }
            resp["thinking_content"]?.jsonPrimitiveOrNull()?.contentOrNull
                ?.takeIf { it.isNotEmpty() }?.let { emitThinking(it) }
            resp["content"]?.jsonPrimitiveOrNull()?.contentOrNull
                ?.takeIf { it.isNotEmpty() }?.let { emitText(it) }
            if (resp["status"]?.jsonPrimitiveOrNull()?.contentOrNull == "FINISHED") {
                finish(allowTerminalCall = true)
            }
            return
        }
        if ((p == "response/fragments" || p == "fragments") && v is JsonArray) {
            handleFragmentsArray(v)
            return
        }
        if (v is JsonPrimitive && v.isString) {
            val text = v.content
            if (text.isEmpty()) return
            when {
                p == "response/thinking_content" || p == "thinking_content" -> {
                    currentFragmentType = "THINK"
                    emitThinking(text)
                }
                p == "response/content" || p == "content" -> {
                    currentFragmentType = "RESPONSE"
                    answerStarted = true
                    emitText(text)
                }
                p != null && p.contains("fragments/") -> {
                    val idxMatch = FRAG_IDX_REGEX.find(p)?.groupValues?.getOrNull(1)?.toIntOrNull()
                        ?: return
                    currentFragmentType = when {
                        idxMatch == -1 -> fragmentTypes.lastOrNull() ?: currentFragmentType
                        idxMatch in fragmentTypes.indices -> fragmentTypes[idxMatch]
                        else -> currentFragmentType
                    }
                    if (currentFragmentType == "RESPONSE") answerStarted = true
                    emitFragmentContent(text)
                }
                p == null && "v" in rootKeys -> {
                    if (!searchTriggered || answerStarted) emitFragmentContent(text)
                }
            }
        }
    }

    private suspend fun handleFragmentsArray(frags: JsonArray) {
        for (el in frags) {
            val frag = el as? JsonObject ?: continue
            val fType = frag["type"]?.jsonPrimitiveOrNull()?.contentOrNull?.uppercase()
            if (fType != null) {
                currentFragmentType = fType
                fragmentTypes += fType
                if (fType == "RESPONSE") answerStarted = true
            }
            val content = frag["content"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
            if (content.isNotEmpty()) emitFragmentContent(content)
        }
    }

    /** Apenas conteúdo de resposta e raciocínio pode entrar no chat. */
    private suspend fun emitFragmentContent(chunk: String, kind: String = currentFragmentType) {
        when (kind) {
            "THINK" -> emitThinking(chunk)
            "RESPONSE" -> emitText(chunk)
        }
    }

    private suspend fun emitThinking(chunk: String) {
        if (!started) start()
        if (activeKind != "thinking") {
            if (activeKind != null && blockIdx >= 0) emitBlockStop()
            blockIdx++
            activeKind = "thinking"
            val startJson = buildJsonObject {
                put("type", "content_block_start")
                put("index", blockIdx)
                put("content_block", buildJsonObject {
                    put("type", "thinking")
                    put("thinking", "")
                })
            }
            emitLine("event: content_block_start\ndata: $startJson\n\n")
        }
        collectedThinking.append(chunk)
        estimatedOutTokens += (chunk.length / 4).coerceAtLeast(1)
        val deltaJson = buildJsonObject {
            put("type", "content_block_delta")
            put("index", blockIdx)
            put("delta", buildJsonObject {
                put("type", "thinking_delta")
                put("thinking", chunk)
            })
        }
        emitLine("event: content_block_delta\ndata: $deltaJson\n\n")
    }

    private suspend fun emitText(chunk: String) {
        val pending = terminalFrame
        if (pending == null || terminal == null) {
            emitVisibleText(chunk)
            return
        }
        pending.append(chunk)
        if (pending.length > DeepSeekWebTerminal.MAX_FRAME_LENGTH) {
            terminalFrame = null
            emitVisibleText(pending.toString())
            return
        }
        if (terminalFrameOpened) return
        // Texto comum antes do marcador segue para o chat; só o marcador (ou um possível
        // início dele, ainda incompleto no streaming) fica retido até o fim da resposta.
        val text = pending.toString()
        val opening = terminal.opening
        val markerAt = text.indexOf(opening)
        val keepFrom = if (markerAt >= 0) markerAt else text.length - partialOpeningLength(text, opening)
        if (markerAt >= 0) terminalFrameOpened = true
        val visible = text.substring(0, keepFrom)
        if (visible.isEmpty() || (visible.isBlank() && collectedText.isEmpty())) return
        pending.setLength(0)
        pending.append(text, keepFrom, text.length)
        emitVisibleText(visible)
    }

    /** Tamanho do maior final de [text] que ainda pode ser o começo de [opening]. */
    private fun partialOpeningLength(text: String, opening: String): Int {
        for (k in minOf(text.length, opening.length - 1) downTo 1) {
            if (text.regionMatches(text.length - k, opening, 0, k)) return k
        }
        return 0
    }

    private suspend fun emitTerminalCall(args: JsonObject) {
        blockIdx++
        activeKind = "tool_use"
        val startJson = buildJsonObject {
            put("type", "content_block_start")
            put("index", blockIdx)
            put("content_block", buildJsonObject {
                put("type", "tool_use")
                put("id", "toolu_${UUID.randomUUID()}")
                put("name", DeepSeekWebTerminal.NAME)
                put("input", buildJsonObject {})
            })
        }
        emitLine("event: content_block_start\ndata: $startJson\n\n")
        val deltaJson = buildJsonObject {
            put("type", "content_block_delta")
            put("index", blockIdx)
            put("delta", buildJsonObject {
                put("type", "input_json_delta")
                put("partial_json", args.toString())
            })
        }
        emitLine("event: content_block_delta\ndata: $deltaJson\n\n")
        emitBlockStop()
    }

    private suspend fun emitVisibleText(chunk: String) {
        if (!started) start()
        if (activeKind != "text") {
            if (activeKind != null && blockIdx >= 0) emitBlockStop()
            blockIdx++
            activeKind = "text"
            val startJson = buildJsonObject {
                put("type", "content_block_start")
                put("index", blockIdx)
                put("content_block", buildJsonObject {
                    put("type", "text")
                    put("text", "")
                })
            }
            emitLine("event: content_block_start\ndata: $startJson\n\n")
        }
        collectedText.append(chunk)
        estimatedOutTokens += (chunk.length / 4).coerceAtLeast(1)
        val deltaJson = buildJsonObject {
            put("type", "content_block_delta")
            put("index", blockIdx)
            put("delta", buildJsonObject {
                put("type", "text_delta")
                put("text", chunk)
            })
        }
        emitLine("event: content_block_delta\ndata: $deltaJson\n\n")
    }

    private suspend fun emitBlockStop() {
        val stopJson = buildJsonObject {
            put("type", "content_block_stop")
            put("index", blockIdx)
        }
        emitLine("event: content_block_stop\ndata: $stopJson\n\n")
        activeKind = null
    }

    private fun messageStartJson(): String = buildJsonObject {
        put("type", "message_start")
        put("message", buildJsonObject {
            put("id", msgId)
            put("type", "message")
            put("role", "assistant")
            put("model", requestedModel)
            put("content", JsonArray(emptyList()))
            put("stop_reason", kotlinx.serialization.json.JsonNull)
            put("stop_sequence", kotlinx.serialization.json.JsonNull)
            put("usage", buildJsonObject {
                put("input_tokens", 0)
                put("output_tokens", 0)
            })
        })
    }.toString()

    companion object {
        private val FRAG_IDX_REGEX = Regex("""fragments/(-?\d+)/content""")
    }
}
