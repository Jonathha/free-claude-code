package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okio.BufferedSource
import java.util.UUID

internal class CodexSseAnthropicRelay(
    private val source: BufferedSource,
    internal val requestedModel: String,
    internal val emitLine: suspend (String) -> Unit,
) {
    internal val msgId = "msg_${UUID.randomUUID().toString().take(14)}"
    internal var blockIdx = -1
    internal var activeKind: String? = null
    internal var activeSummaryPart: Pair<String?, String?>? = null
    internal var streamedAnyText = false
    internal var streamedAnyTool = false
    internal var stopReason = "end_turn"
    internal var outTokens = 0
    internal var inTokens = 0
    private var terminalError: String? = null
    private var receivedTerminalEvent = false
    internal val codexToolBlocks = mutableMapOf<String, Int>()
    internal val codexToolArgsSeen = mutableMapOf<String, Boolean>()

    suspend fun run() {
        emitLine("event: message_start\ndata: ${codexMessageStart()}\n\n")
        while (!source.exhausted()) {
            val line = source.readUtf8Line() ?: break
            if (!line.startsWith("data:")) continue
            val payload = line.removePrefix("data:").trim()
            if (payload.isEmpty() || payload == "[DONE]") continue
            val chunk = runCatching { WireTranslators.parseObject(payload) }.getOrNull() ?: continue
            dispatchCodexEvent(chunk)
            if (receivedTerminalEvent) break
        }
        if (!receivedTerminalEvent) terminalError = "Resposta do provedor interrompida antes da conclusão."
        val error = terminalError
        if (error != null) {
            if (activeKind != "tool_use") closeCodexBlock()
            emitLine("event: error\ndata: ${buildJsonObject {
                put("type", "error")
                put("error", buildJsonObject { put("type", "api_error"); put("message", error) })
            }}\n\n")
            return
        }
        if (blockIdx < 0) {
            ensureCodexBlock("text")
        }
        closeCodexBlock()
        emitCodexRelayEnd()
    }

    private suspend fun dispatchCodexEvent(chunk: kotlinx.serialization.json.JsonObject) {
        when (chunk["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
            "response.reasoning_summary_text.delta" -> handleCodexReasoningDelta(chunk)
            "response.output_text.delta" -> handleCodexTextDelta(chunk)
            "response.output_item.added" -> handleCodexItemAdded(chunk)
            "response.function_call_arguments.delta" -> handleCodexArgsDelta(chunk)
            "response.output_item.done" -> handleCodexItemDone(chunk)
            "response.completed" -> {
                receivedTerminalEvent = true
                handleCodexCompleted(chunk)
            }
            "response.incomplete" -> {
                receivedTerminalEvent = true
                val response = chunk["response"] as? JsonObject
                val reason = (response?.get("incomplete_details") as? JsonObject)
                    ?.get("reason")?.jsonPrimitiveOrNull()?.contentOrNull
                if (reason == "max_output_tokens" && !streamedAnyTool) {
                    stopReason = "max_tokens"
                    handleCodexCompleted(chunk, allowTools = false)
                } else terminalError = "Resposta incompleta do provedor: ${reason ?: "motivo não informado"}."
            }
            "response.failed", "error" -> {
                receivedTerminalEvent = true
                val error = ((chunk["response"] as? JsonObject)?.get("error") ?: chunk["error"]) as? JsonObject
                val message = error?.get("message")?.jsonPrimitiveOrNull()?.contentOrNull
                    ?: chunk["message"]?.jsonPrimitiveOrNull()?.contentOrNull
                val code = error?.get("code")?.jsonPrimitiveOrNull()?.contentOrNull
                    ?: chunk["code"]?.jsonPrimitiveOrNull()?.contentOrNull
                terminalError = listOfNotNull(code, message).joinToString(": ").ifBlank { "Falha na resposta do provedor." }
            }
        }
    }
}
