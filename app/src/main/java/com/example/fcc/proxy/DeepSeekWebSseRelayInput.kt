package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

internal suspend fun DeepSeekWebSseRelayState.onSseLine(rawLine: String): Boolean {
    if (finished) return false
    val line = rawLine.trim()
    val payload = when {
        line.startsWith("data:") -> line.removePrefix("data:").trim()
        line.startsWith("{") -> line
        else -> return true
    }
    if (payload.isEmpty()) return true
    if (payload == "[DONE]") {
        finish(allowTerminalCall = true)
        return false
    }
    val root = runCatching { WireTranslators.parseObject(payload) }.getOrNull() ?: return true

    extractStreamError(root)?.let { errMsg ->
        streamErrorMessage = errMsg
        return false
    }

    // OpenAI-style delta fallback
    val choices = root["choices"] as? JsonArray
    if (choices != null && choices.isNotEmpty()) {
        val delta = (choices.firstOrNull() as? JsonObject)?.get("delta") as? JsonObject
        if (delta != null) {
            delta["reasoning_content"]?.jsonPrimitiveOrNull()?.contentOrNull
                ?.takeIf { it.isNotEmpty() }?.let { emitThinking(it) }
            delta["content"]?.jsonPrimitiveOrNull()?.contentOrNull
                ?.takeIf { it.isNotEmpty() }?.let { emitText(it) }
        }
        val fr = (choices.firstOrNull() as? JsonObject)?.get("finish_reason")
            ?.jsonPrimitiveOrNull()?.contentOrNull
        if (fr != null) {
            finish(allowTerminalCall = fr == "stop")
            return false
        }
        return true
    }

    applyPatch(
        p = root["p"]?.jsonPrimitiveOrNull()?.contentOrNull,
        v = root["v"],
        rootKeys = root.keys,
    )
    return !finished
}

private fun extractStreamError(root: JsonObject): String? {
    val code = root["code"]?.jsonPrimitiveOrNull()?.intOrNull
    if (code != null && code != 0) {
        val msg = root["msg"]?.jsonPrimitiveOrNull()?.contentOrNull
            ?: root["message"]?.jsonPrimitiveOrNull()?.contentOrNull
            ?: "Erro DeepSeek Web (code $code)"
        return msg
    }
    val errObj = root["error"] as? JsonObject
    if (errObj != null) {
        return errObj["message"]?.jsonPrimitiveOrNull()?.contentOrNull
            ?: errObj["msg"]?.jsonPrimitiveOrNull()?.contentOrNull
            ?: errObj.toString()
    }
    return null
}
