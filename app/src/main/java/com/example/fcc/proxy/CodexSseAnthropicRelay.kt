package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.contentOrNull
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
            "response.completed" -> handleCodexCompleted(chunk)
        }
    }
}
