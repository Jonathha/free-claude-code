package com.example.fcc.proxy

import okio.BufferedSource
import java.util.UUID

internal class OpenAiSseAnthropicRelay(
    private val source: BufferedSource,
    internal val requestedModel: String,
    internal val emitLine: suspend (String) -> Unit,
) {
    internal val msgId = "msg_${UUID.randomUUID().toString().take(14)}"
    internal var blockIdx = -1
    internal var currentKind: String? = null
    internal val toolIndexMap = mutableMapOf<Int, Int>()
    internal var stopReason = "end_turn"
    internal var outTokens = 0
    internal var receivedTerminalEvent = false
    internal var invalidFinishReason = false

    suspend fun run() {
        emitLine("event: message_start\ndata: ${messageStartEnvelope()}\n\n")
        while (!source.exhausted()) {
            val line = source.readUtf8Line() ?: break
            if (!line.startsWith("data:")) continue
            val payload = line.removePrefix("data:").trim()
            if (payload == "[DONE]") {
                if (toolIndexMap.isEmpty() && !invalidFinishReason) receivedTerminalEvent = true
                break
            }
            if (payload.isEmpty()) continue
            val chunk = runCatching { WireTranslators.parseObject(payload) }.getOrNull() ?: continue
            handleOpenAiChunk(chunk)
        }
        if (!receivedTerminalEvent || invalidFinishReason ||
            (toolIndexMap.isNotEmpty() && stopReason != "tool_use")) {
            emitInterruptedAnthropicStream(emitLine)
            return
        }
        finishOpenAiRelay()
    }
}
