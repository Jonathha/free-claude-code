package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal suspend fun DeepSeekWebSseRelayState.applyPatch(p: String?, v: JsonElement?, rootKeys: Set<String> = emptySet()) {
    if (v == null) return
    webSearch.capture(p, v)
    if (!searchTriggered && webSearch.snapshot().triggered == true) {
        searchTriggered = true
        answerStarted = false
    }
    val researchPath = p?.lowercase().orEmpty()
    if (listOf("search", "citation", "reference", "source", "web_fetch").any { it in researchPath }) {
        return
    }
    if ((p == "response" || p == null) && v is JsonArray) {
        for (el in v) {
            val obj = el as? JsonObject ?: continue
            applyPatch(
                p = obj["p"]?.jsonPrimitiveOrNull()?.contentOrNull,
                v = obj["v"],
                rootKeys = obj.keys,
            )
        }
        return
    }
    if (p == "status" || p == "response/status") {
        if (v.jsonPrimitiveOrNull()?.contentOrNull == "FINISHED") {
            finish(allowTerminalCall = true)
        }
        return
    }
    if (p != null && p.endsWith("/type") && v is JsonPrimitive && v.isString) {
        currentFragmentType = v.content.uppercase()
        if (currentFragmentType == "RESPONSE") answerStarted = true
        return
    }
    if (v is JsonObject) {
        applyObjectPatch(v)
        return
    }
    if ((p == "response/fragments" || p == "fragments") && v is JsonArray) {
        handleFragmentsArray(v)
        return
    }
    if (v is JsonPrimitive && v.isString) applyPrimitivePatch(p, v, rootKeys)
}

private suspend fun DeepSeekWebSseRelayState.applyObjectPatch(v: JsonObject) {
    val resp = (v["response"] as? JsonObject) ?: v
    (resp["fragments"] as? JsonArray)?.let { frags ->
        handleFragmentsArray(frags)
        if (resp["status"]?.jsonPrimitiveOrNull()?.contentOrNull == "FINISHED") {
            finish(allowTerminalCall = true)
        }
        return
    }
    val fragmentType = resp["type"]?.jsonPrimitiveOrNull()?.contentOrNull?.uppercase()
    val fragmentContent = resp["content"]?.jsonPrimitiveOrNull()?.contentOrNull
    if (fragmentType != null && fragmentContent != null) {
        currentFragmentType = fragmentType
        if (fragmentTypes.lastOrNull() != fragmentType) {
            fragmentTypes += fragmentType
        }
        if (fragmentType == "RESPONSE") answerStarted = true
        if (fragmentContent.isNotEmpty()) emitFragmentContent(fragmentContent, fragmentType)
        if (resp["status"]?.jsonPrimitiveOrNull()?.contentOrNull == "FINISHED") {
            finish(allowTerminalCall = true)
        }
        return
    }
    resp["thinking_content"]?.jsonPrimitiveOrNull()?.contentOrNull
        ?.takeIf { it.isNotEmpty() }?.let { emitThinking(it) }
    resp["content"]?.jsonPrimitiveOrNull()?.contentOrNull
        ?.takeIf { it.isNotEmpty() }?.let { emitText(it) }
    if (resp["status"]?.jsonPrimitiveOrNull()?.contentOrNull == "FINISHED") {
        finish(allowTerminalCall = true)
    }
    return
}
