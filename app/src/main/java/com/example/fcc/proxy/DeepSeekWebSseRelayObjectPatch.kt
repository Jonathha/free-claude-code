package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

internal suspend fun DeepSeekWebSseRelayState.applyResponseStatus(status: String?) {
    when (status) {
        "FINISHED" -> signalSegmentEnd(DeepSeekSegmentEnd.WEB_FINISHED)
        // Do not interpret generic failure, network interruption, or unknown statuses as a limit.
        "MAX_TOKENS", "LENGTH" -> if (deferSegmentFinish) signalSegmentEnd(DeepSeekSegmentEnd.LENGTH)
    }
}

internal suspend fun DeepSeekWebSseRelayState.applyObjectPatch(v: JsonObject, operation: String?, snapshotPath: Boolean) {
    val response = v["response"] as? JsonObject
    val resp = response ?: v
    if (deferSegmentFinish && (response != null || snapshotPath) &&
        !segment.acceptMessageId(resp["message_id"]?.jsonPrimitiveOrNull()?.longOrNull)
    ) {
        streamErrorMessage = "O DeepSeek Web retornou outra mensagem durante a retomada."
        return
    }
    if (deferSegmentFinish) resp["has_pending_fragment"]?.jsonPrimitiveOrNull()?.booleanOrNull
        ?.let { segment.hasPendingFragment = it }
    val status = resp["status"]?.jsonPrimitiveOrNull()?.contentOrNull
    (resp["fragments"] as? JsonArray)?.let { frags ->
        handleFragmentsArray(frags, operation, snapshot = response != null || snapshotPath)
        applyResponseStatus(status)
        return
    }
    val fragmentType = resp["type"]?.jsonPrimitiveOrNull()?.contentOrNull?.uppercase()
    val fragmentContent = resp["content"]?.jsonPrimitiveOrNull()?.contentOrNull
    if (fragmentType != null && fragmentContent != null) {
        currentFragmentType = fragmentType
        if (fragmentTypes.lastOrNull() != fragmentType) fragmentTypes += fragmentType
        if (fragmentType == "RESPONSE") answerStarted = true
        if (fragmentContent.isNotEmpty()) emitFragmentContent(fragmentContent, fragmentType, appendMode(operation))
        applyResponseStatus(status)
        return
    }
    resp["thinking_content"]?.jsonPrimitiveOrNull()?.contentOrNull
        ?.takeIf { it.isNotEmpty() }?.let { emitThinking(it) }
    resp["content"]?.jsonPrimitiveOrNull()?.contentOrNull?.takeIf { it.isNotEmpty() }
        ?.let { emitText(it, if (response != null || snapshotPath) DeepSeekSegmentTextMode.SNAPSHOT else appendMode(operation)) }
    applyResponseStatus(status)
}

internal fun appendMode(operation: String?): DeepSeekSegmentTextMode =
    if (operation == "APPEND") DeepSeekSegmentTextMode.APPEND else DeepSeekSegmentTextMode.UNKNOWN
