package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.put

internal fun openAiChatAsAnthropic(req: JsonObject): JsonObject {
    val sys = mutableListOf<String>()
    val msgs = mutableListOf<JsonObject>()
    req["messages"]?.jsonArray?.forEach { el ->
        val obj = el as? JsonObject ?: return@forEach
        val role = obj["role"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "user"
        if (role == "system" || role == "developer") {
            obj["content"]?.jsonPrimitiveOrNull()?.contentOrNull?.let { sys += it }
        } else {
            msgs += obj
        }
    }
    return buildJsonObject {
        put("model", req["model"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "")
        if (sys.isNotEmpty()) put("system", sys.joinToString("\n"))
        put("messages", JsonArray(msgs))
        req["max_tokens"]?.let { put("max_tokens", it) }
        req["temperature"]?.let { put("temperature", it) }
        req["top_p"]?.let { put("top_p", it) }
    }
}

internal fun geminiAsAnthropic(req: JsonObject): JsonObject {
    val msgs = mutableListOf<JsonObject>()
    (req["contents"] as? JsonArray)?.forEach { el ->
        val c = el as? JsonObject ?: return@forEach
        val role = if (c["role"]?.jsonPrimitiveOrNull()?.contentOrNull == "model") "assistant" else "user"
        val text = (c["parts"] as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.get("text")?.jsonPrimitiveOrNull()?.contentOrNull }
            ?.joinToString("")
            .orEmpty()
        msgs += buildJsonObject {
            put("role", role)
            put("content", text)
        }
    }
    return buildJsonObject {
        put("messages", JsonArray(msgs))
        (req["systemInstruction"] as? JsonObject)?.get("parts")?.let { parts ->
            val txt = (parts as? JsonArray)
                ?.mapNotNull { (it as? JsonObject)?.get("text")?.jsonPrimitiveOrNull()?.contentOrNull }
                ?.joinToString("\n")
            if (!txt.isNullOrBlank()) put("system", txt)
        }
    }
}
