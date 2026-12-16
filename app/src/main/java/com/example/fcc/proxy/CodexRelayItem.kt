package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import java.util.UUID

internal suspend fun CodexSseAnthropicRelay.handleCodexItemAdded(chunk: JsonObject) {
    val item = chunk["item"] as? JsonObject
    if (item?.get("type")?.jsonPrimitiveOrNull()?.contentOrNull == "function_call") {
        closeCodexBlock()
        blockIdx++
        activeKind = "tool_use"
        streamedAnyTool = true
        stopReason = "tool_use"
        val itemId = item["id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "item_$blockIdx"
        val callId = item["call_id"]?.jsonPrimitiveOrNull()?.contentOrNull
            ?: "toolu_${UUID.randomUUID().toString().take(8)}"
        val name = item["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool"
        codexToolBlocks[itemId] = blockIdx
        codexToolArgsSeen[itemId] = false
        emitCodexToolStart(callId, name)
        val initialArgs = item["arguments"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
        if (initialArgs.isNotEmpty()) {
            codexToolArgsSeen[itemId] = true
            emitCodexArgsDelta(blockIdx, initialArgs)
        }
    }
}

internal suspend fun CodexSseAnthropicRelay.handleCodexArgsDelta(chunk: JsonObject) {
    val itemId = chunk["item_id"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
    val targetIdx = codexToolBlocks[itemId]
    val delta = chunk["delta"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
    if (targetIdx != null && delta.isNotEmpty()) {
        codexToolArgsSeen[itemId] = true
        emitCodexArgsDelta(targetIdx, delta)
    }
}

internal suspend fun CodexSseAnthropicRelay.handleCodexItemDone(chunk: JsonObject) {
    val item = chunk["item"] as? JsonObject
    if (item?.get("type")?.jsonPrimitiveOrNull()?.contentOrNull == "function_call") {
        val itemId = item["id"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
        val targetIdx = codexToolBlocks[itemId]
        if (targetIdx != null && codexToolArgsSeen[itemId] != true) {
            val finalArgs = item["arguments"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
            if (finalArgs.isNotEmpty()) {
                codexToolArgsSeen[itemId] = true
                emitCodexArgsDelta(targetIdx, finalArgs)
            }
        }
        if (activeKind == "tool_use" && blockIdx == targetIdx) {
            closeCodexBlock()
        }
    }
}
