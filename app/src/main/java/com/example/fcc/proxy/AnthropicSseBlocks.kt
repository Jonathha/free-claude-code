package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull

internal fun emitAnthropicSseBlock(w: AnthropicSseWriter, idx: Int, block: JsonObject) {
    when (block["type"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "text") {
        "thinking" -> emitAnthropicSseThinking(w, idx, block)
        "tool_use" -> emitAnthropicSseToolUse(w, idx, block)
        else -> emitAnthropicSseText(w, idx, block)
    }
}
