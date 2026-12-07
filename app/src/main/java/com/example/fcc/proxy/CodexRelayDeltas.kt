package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

internal suspend fun CodexSseAnthropicRelay.handleCodexReasoningDelta(chunk: JsonObject) {
    val delta = chunk["delta"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
    if (delta.isNotEmpty()) {
        val itemId = chunk["item_id"]?.jsonPrimitiveOrNull()?.contentOrNull
        val summaryIndex = chunk["summary_index"]?.jsonPrimitiveOrNull()?.contentOrNull
        val part = if (itemId != null || summaryIndex != null) itemId to summaryIndex else null
        if (activeKind == "thinking" && part != null && activeSummaryPart != null && part != activeSummaryPart)
            closeCodexBlock()
        ensureCodexBlock("thinking")
        if (part != null) activeSummaryPart = part
        emitLine("event: content_block_delta\ndata: ${
            buildJsonObject {
                put("type", "content_block_delta")
                put("index", blockIdx)
                put("delta", buildJsonObject {
                    put("type", "thinking_delta")
                    put("thinking", delta)
                    put("fcc_public_summary", true)
                })
            }
        }\n\n")
    }
}

internal suspend fun CodexSseAnthropicRelay.handleCodexTextDelta(chunk: JsonObject) {
    val delta = chunk["delta"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
    if (delta.isNotEmpty()) {
        streamedAnyText = true
        ensureCodexBlock("text")
        emitCodexTextDeltaText(delta)
    }
}
