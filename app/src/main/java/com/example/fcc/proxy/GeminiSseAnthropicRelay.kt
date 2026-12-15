package com.example.fcc.proxy

import okio.BufferedSource
import java.util.UUID

internal class GeminiSseAnthropicRelay(
    private val source: BufferedSource,
    internal val requestedModel: String,
    internal val emitLine: suspend (String) -> Unit,
) {
    internal val msgId = "msg_${UUID.randomUUID().toString().take(14)}"
    internal var blockIdx = -1
    internal var activeKind: String? = null
    internal var stopReason = "end_turn"
    internal var outTokens = 0
    internal var receivedTerminalEvent = false
    internal var invalidFinishReason = false

    suspend fun run() {
        emitLine("event: message_start\ndata: ${geminiMessageStart()}\n\n")
        while (!source.exhausted()) {
            val line = source.readUtf8Line() ?: break
            if (!line.startsWith("data:")) continue
            val payload = line.removePrefix("data:").trim()
            if (payload.isEmpty() || payload == "[DONE]") continue
            val chunk = runCatching { WireTranslators.parseObject(payload) }.getOrNull() ?: continue
            handleGeminiChunk(chunk)
        }
        if (!receivedTerminalEvent || invalidFinishReason) {
            emitInterruptedAnthropicStream(emitLine)
            return
        }
        if (activeKind != null && blockIdx >= 0) {
            emitGeminiBlockStop()
        }
        emitGeminiRelayEnd()
    }
}
