package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import java.util.UUID

internal fun CodexSseAccumulator.handleItemAdded(obj: JsonObject) {
    val item = obj["item"] as? JsonObject ?: return
    if (item["type"]?.jsonPrimitiveOrNull()?.contentOrNull != "function_call") return
    val itemId = item["id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: UUID.randomUUID().toString()
    val callId = item["call_id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: itemId
    val name = item["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool"
    val argsInit = item["arguments"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
    toolCallsByItemId[itemId] = PendingCodexCall(callId, name, StringBuilder(argsInit))
}

internal fun CodexSseAccumulator.handleArgsDelta(obj: JsonObject) {
    val itemId = obj["item_id"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
    val delta = obj["delta"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
    toolCallsByItemId[itemId]?.args?.append(delta)
}

internal fun CodexSseAccumulator.handleItemDone(obj: JsonObject) {
    val item = obj["item"] as? JsonObject ?: return
    if (item["type"]?.jsonPrimitiveOrNull()?.contentOrNull != "function_call") return
    val itemId = item["id"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
    val pending = toolCallsByItemId.remove(itemId)
    val callId = item["call_id"]?.jsonPrimitiveOrNull()?.contentOrNull
        ?: pending?.callId
        ?: "toolu_${UUID.randomUUID().toString().take(8)}"
    val name = item["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: pending?.name ?: "tool"
    val args = item["arguments"]?.jsonPrimitiveOrNull()?.contentOrNull
        ?: pending?.args?.toString().orEmpty()
    completedToolCalls += Triple(callId, name, args.ifBlank { "{}" })
}
