package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

internal suspend fun DeepSeekWebSseRelayState.applyPatch(
    p: String?,
    v: JsonElement?,
    rootKeys: Set<String> = emptySet(),
    operation: String? = null,
) {
    if (v == null || streamErrorMessage != null) return
    if (deferSegmentFinish && (p != null || operation != null || v !is JsonPrimitive)) {
        segment.implicitAppend = false
    }
    webSearch.capture(p, v)
    if (!searchTriggered && webSearch.snapshot().triggered == true) {
        searchTriggered = true
        answerStarted = false
    }
    val researchPath = p?.lowercase().orEmpty()
    if (listOf("search", "citation", "reference", "source", "web_fetch").any { it in researchPath }) return
    if ((p == "response" || p == null) && v is JsonArray) {
        for (el in v) {
            val obj = el as? JsonObject ?: continue
            applyPatch(
                p = obj["p"]?.jsonPrimitiveOrNull()?.contentOrNull,
                v = obj["v"],
                rootKeys = obj.keys,
                operation = obj["o"]?.jsonPrimitiveOrNull()?.contentOrNull,
            )
        }
        return
    }
    if (deferSegmentFinish && (p == "has_pending_fragment" || p == "response/has_pending_fragment")) {
        segment.hasPendingFragment = v.jsonPrimitiveOrNull()?.booleanOrNull
        return
    }
    if (p == "status" || p == "response/status") {
        applyResponseStatus(v.jsonPrimitiveOrNull()?.contentOrNull)
        return
    }
    if (deferSegmentFinish && segment.end != null) {
        // Only status/identity metadata may still update a finished segment.
        val response = (v as? JsonObject)?.get("response") as? JsonObject
            ?: (v as? JsonObject)?.takeIf { p == "response" }
        if (response != null) {
            if (!segment.acceptMessageId(response["message_id"]?.jsonPrimitiveOrNull()?.longOrNull)) {
                streamErrorMessage = "O DeepSeek Web retornou outra mensagem durante a retomada."
                return
            }
            response["has_pending_fragment"]?.jsonPrimitiveOrNull()?.booleanOrNull?.let { segment.hasPendingFragment = it }
            applyResponseStatus(response["status"]?.jsonPrimitiveOrNull()?.contentOrNull)
        }
        return
    }
    if (p != null && p.endsWith("/type") && v is JsonPrimitive && v.isString) {
        currentFragmentType = v.content.uppercase()
        if (currentFragmentType == "RESPONSE") answerStarted = true
        return
    }
    if (v is JsonObject) {
        applyObjectPatch(v, operation, snapshotPath = p == "response")
        return
    }
    if ((p == "response/fragments" || p == "fragments") && v is JsonArray) {
        handleFragmentsArray(v, operation)
        return
    }
    if (v is JsonPrimitive && v.isString) applyPrimitivePatch(p, v, rootKeys, operation)
}
