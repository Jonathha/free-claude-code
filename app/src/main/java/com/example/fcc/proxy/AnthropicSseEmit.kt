package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

internal fun emitAnthropicSseFromCompleteImpl(anthResp: JsonObject): String {
    val w = AnthropicSseWriter()
    val msgId = anthResp["id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "msg_1"
    val model = anthResp["model"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "claude-sonnet-4-6"
    val usage = anthResp["usage"]?.jsonObject
    val inTok = usage?.get("input_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0
    val outTok = usage?.get("output_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0
    val stopReason = anthResp["stop_reason"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "end_turn"

    w.event("message_start", anthropicSseMessageStart(msgId, model, inTok))

    val blocks = anthResp["content"]?.jsonArray.orEmpty()
    blocks.forEachIndexed { idx, el ->
        val block = el as? JsonObject ?: return@forEachIndexed
        emitAnthropicSseBlock(w, idx, block)
        w.event("content_block_stop", buildJsonObject {
            put("type", "content_block_stop")
            put("index", idx)
        })
    }

    w.event("message_delta", anthropicSseMessageDelta(stopReason, outTok))
    w.event("message_stop", buildJsonObject { put("type", "message_stop") })
    return w.toString()
}
