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
        return signalSegmentEnd(DeepSeekSegmentEnd.WEB_FINISHED)
    }
    val root = runCatching { WireTranslators.parseObject(payload) }.getOrNull() ?: return true

    extractStreamError(root)?.let { errMsg ->
        streamErrorMessage = errMsg
        return false
    }

    if (deferSegmentFinish && !segment.acceptIdentity(root)) {
        streamErrorMessage = "O DeepSeek Web retornou outra mensagem durante a retomada."
        return false
    }
    // Final status and [DONE] may arrive separately; don't append data after either.
    if (deferSegmentFinish && segment.end != null) return true

    // OpenAI-style delta fallback
    val choices = root["choices"] as? JsonArray
    if (choices != null && choices.isNotEmpty()) {
        val delta = (choices.firstOrNull() as? JsonObject)?.get("delta") as? JsonObject
        if (delta != null) {
            delta["reasoning_content"]?.jsonPrimitiveOrNull()?.contentOrNull
                ?.takeIf { it.isNotEmpty() }?.let { emitThinking(it) }
            delta["content"]?.jsonPrimitiveOrNull()?.contentOrNull
                ?.takeIf { it.isNotEmpty() }?.let { emitText(it, DeepSeekSegmentTextMode.APPEND) }
        }
        val fr = (choices.firstOrNull() as? JsonObject)?.get("finish_reason")
            ?.jsonPrimitiveOrNull()?.contentOrNull
        if (fr != null) {
            return signalSegmentEnd(when (fr) {
                "stop" -> DeepSeekSegmentEnd.STOP
                "length" -> DeepSeekSegmentEnd.LENGTH
                else -> DeepSeekSegmentEnd.OTHER
            })
        }
        return streamErrorMessage == null
    }

    applyPatch(
        p = root["p"]?.jsonPrimitiveOrNull()?.contentOrNull,
        v = root["v"],
        rootKeys = root.keys,
        operation = root["o"]?.jsonPrimitiveOrNull()?.contentOrNull,
    )
    return !finished && streamErrorMessage == null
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
