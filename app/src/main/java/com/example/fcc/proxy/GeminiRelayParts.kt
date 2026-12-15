package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.put

internal suspend fun GeminiSseAnthropicRelay.handleGeminiChunk(chunk: JsonObject) {
    (chunk["usageMetadata"] as? JsonObject)?.get("candidatesTokenCount")
        ?.jsonPrimitiveOrNull()?.intOrNull?.let { outTokens = it }
    val cand = chunk["candidates"]?.jsonArray?.firstOrNull() as? JsonObject ?: return
    when (cand["finishReason"]?.jsonPrimitiveOrNull()?.contentOrNull) {
        "MAX_TOKENS" -> {
            receivedTerminalEvent = true
            if (stopReason == "tool_use") invalidFinishReason = true
            stopReason = "max_tokens"
        }
        "STOP" -> {
            receivedTerminalEvent = true
            if (stopReason != "tool_use") stopReason = "end_turn"
        }
        null, "", "FINISH_REASON_UNSPECIFIED" -> Unit
        else -> invalidFinishReason = true
    }
    val parts = (cand["content"] as? JsonObject)?.get("parts") as? JsonArray ?: return
    for (pEl in parts) {
        val p = pEl as? JsonObject ?: continue
        handleGeminiPart(p)
    }
    if (cand["finishReason"]?.jsonPrimitiveOrNull()?.contentOrNull == "MAX_TOKENS" && stopReason == "tool_use") {
        invalidFinishReason = true
    }
}

internal suspend fun GeminiSseAnthropicRelay.handleGeminiPart(p: JsonObject) {
    val isThought = p["thought"]?.jsonPrimitiveOrNull()?.booleanOrNull == true
    val text = p["text"]?.jsonPrimitiveOrNull()?.contentOrNull
    if (!text.isNullOrEmpty()) {
        val targetKind = if (isThought) "thinking" else "text"
        if (activeKind != targetKind) {
            if (blockIdx >= 0) emitGeminiBlockStop()
            blockIdx++
            activeKind = targetKind
            emitLine("event: content_block_start\ndata: ${
                buildJsonObject {
                    put("type", "content_block_start")
                    put("index", blockIdx)
                    put("content_block", buildJsonObject {
                        put("type", targetKind)
                        put(targetKind, "")
                    })
                }
            }\n\n")
        }
        emitLine("event: content_block_delta\ndata: ${
            buildJsonObject {
                put("type", "content_block_delta")
                put("index", blockIdx)
                put("delta", buildJsonObject {
                    put("type", if (isThought) "thinking_delta" else "text_delta")
                    put(targetKind, text)
                    if (isThought) put("fcc_public_summary", true)
                })
            }
        }\n\n")
    }
    val fn = p["functionCall"] as? JsonObject
    if (fn != null) {
        handleGeminiFunctionCall(fn, p)
    }
}
