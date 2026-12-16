package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.util.UUID

internal fun CodexSseAccumulator.handleCompleted(obj: JsonObject) {
    val resp = obj["response"] as? JsonObject ?: return
    val usage = resp["usage"] as? JsonObject
    inTok = usage?.get("input_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: inTok
    outTok = usage?.get("output_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: outTok
    if (textBuf.isEmpty()) {
        resp["output_text"]?.jsonPrimitiveOrNull()?.contentOrNull?.let { textBuf.append(it) }
    }
    if (completedToolCalls.isNotEmpty() || toolCallsByItemId.isNotEmpty()) return
    (resp["output"] as? JsonArray)?.forEach { outEl ->
        val item = outEl as? JsonObject ?: return@forEach
        if (item["type"]?.jsonPrimitiveOrNull()?.contentOrNull != "function_call") return@forEach
        val callId = item["call_id"]?.jsonPrimitiveOrNull()?.contentOrNull
            ?: "toolu_${UUID.randomUUID().toString().take(8)}"
        val name = item["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool"
        val args = item["arguments"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "{}"
        completedToolCalls += Triple(callId, name, args.ifBlank { "{}" })
    }
}
