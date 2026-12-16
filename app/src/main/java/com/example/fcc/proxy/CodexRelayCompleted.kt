package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.util.UUID

internal suspend fun CodexSseAnthropicRelay.handleCodexCompleted(chunk: JsonObject, allowTools: Boolean = true) {
    val resp = chunk["response"] as? JsonObject
    (resp?.get("usage") as? JsonObject)?.get("output_tokens")
        ?.jsonPrimitiveOrNull()?.intOrNull?.let { outTokens = it }
    (resp?.get("usage") as? JsonObject)?.get("input_tokens")
        ?.jsonPrimitiveOrNull()?.intOrNull?.let { inTokens = it }
    if (!streamedAnyText) {
        val fallbackText = resp?.get("output_text")?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
        if (fallbackText.isNotEmpty()) {
            streamedAnyText = true
            ensureCodexBlock("text")
            emitCodexTextDeltaText(fallbackText)
        }
    }
    if (allowTools && !streamedAnyTool) {
        emitCodexCompletedToolCalls(resp)
    }
}

internal suspend fun CodexSseAnthropicRelay.emitCodexCompletedToolCalls(resp: JsonObject?) {
    (resp?.get("output") as? JsonArray)?.forEach { outEl ->
        val item = outEl as? JsonObject ?: return@forEach
        if (item["type"]?.jsonPrimitiveOrNull()?.contentOrNull == "function_call") {
            closeCodexBlock()
            blockIdx++
            activeKind = "tool_use"
            streamedAnyTool = true
            stopReason = "tool_use"
            val callId = item["call_id"]?.jsonPrimitiveOrNull()?.contentOrNull
                ?: "toolu_${UUID.randomUUID().toString().take(8)}"
            val name = item["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool"
            val args = item["arguments"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "{}"
            emitCodexToolStart(callId, name)
            emitCodexArgsDelta(blockIdx, args)
            closeCodexBlock()
        }
    }
}
