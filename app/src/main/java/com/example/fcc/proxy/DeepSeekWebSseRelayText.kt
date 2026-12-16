package com.example.fcc.proxy

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal suspend fun DeepSeekWebSseRelayState.emitThinking(chunk: String) {
    if (hideNativeThinking) return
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

internal suspend fun DeepSeekWebSseRelayState.emitText(
    chunk: String,
    mode: DeepSeekSegmentTextMode = DeepSeekSegmentTextMode.UNKNOWN,
) {
    if (chunk.isEmpty() || streamErrorMessage != null) return
    val accepted = if (deferSegmentFinish) segment.acceptText(chunk, mode) else chunk
    if (accepted == null) {
        streamErrorMessage = "Não foi possível confirmar o trecho retomado do DeepSeek Web."
        return
    }
    if (accepted.isEmpty()) return
    receivedResponseContent = true
    val visible = terminalScanner?.accept(accepted) ?: accepted
    if (visible.isNotEmpty()) emitVisibleText(visible)
}

internal suspend fun DeepSeekWebSseRelayState.emitVisibleText(chunk: String) {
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
