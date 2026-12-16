package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal suspend fun DeepSeekWebSseRelayState.applyPrimitivePatch(
    p: String?, v: JsonPrimitive, rootKeys: Set<String>, operation: String?,
) {
    val text = v.content
    if (text.isEmpty()) return
    val mode = if (p == null && operation == null && rootKeys == setOf("v") && segment.implicitAppend)
        DeepSeekSegmentTextMode.APPEND else appendMode(operation)
    val contentPath = p == "response/content" || p == "content" ||
        p == "response/thinking_content" || p == "thinking_content" ||
        p?.let { FRAG_IDX_REGEX.containsMatchIn(it) } == true
    if (p != null || operation != null) {
        segment.implicitAppend = contentPath && mode == DeepSeekSegmentTextMode.APPEND
    }
    when {
        p == "response/thinking_content" || p == "thinking_content" -> {
            currentFragmentType = "THINK"
            emitThinking(text)
        }
        p == "response/content" || p == "content" -> {
            currentFragmentType = "RESPONSE"
            answerStarted = true
            emitText(text, mode)
        }
        p != null && p.contains("fragments/") -> {
            val idxMatch = FRAG_IDX_REGEX.find(p)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: return
            currentFragmentType = when {
                idxMatch == -1 -> fragmentTypes.lastOrNull() ?: currentFragmentType
                idxMatch in fragmentTypes.indices -> fragmentTypes[idxMatch]
                else -> currentFragmentType
            }
            if (currentFragmentType == "RESPONSE") answerStarted = true
            emitFragmentContent(text, mode = mode)
        }
        p == null && "v" in rootKeys -> {
            if (!searchTriggered || answerStarted) emitFragmentContent(text, mode = mode)
        }
    }
}

internal suspend fun DeepSeekWebSseRelayState.handleFragmentsArray(
    frags: JsonArray, operation: String?, snapshot: Boolean = false,
) {
    segment.implicitAppend = false
    val fullResponse = deferSegmentFinish && segment.resumed && snapshot && operation != "APPEND"
    if (fullResponse) fragmentTypes.clear()
    val snapshotText = if (fullResponse) StringBuilder() else null
    for (el in frags) {
        val frag = el as? JsonObject ?: continue
        val fType = frag["type"]?.jsonPrimitiveOrNull()?.contentOrNull?.uppercase()
        if (fType != null) {
            currentFragmentType = fType
            fragmentTypes += fType
            if (fType == "RESPONSE") answerStarted = true
        } else if (fullResponse) {
            streamErrorMessage = "O DeepSeek Web retornou fragmentos sem tipo durante a retomada."
            return
        }
        val content = frag["content"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
        if (content.isEmpty()) continue
        if (snapshotText != null) {
            if (currentFragmentType == "RESPONSE") snapshotText.append(content)
        } else emitFragmentContent(content, mode = appendMode(operation))
    }
    snapshotText?.takeIf { it.isNotEmpty() }?.let { emitText(it.toString(), DeepSeekSegmentTextMode.SNAPSHOT) }
}

/** Search metadata and private thinking do not become public progress. */
internal suspend fun DeepSeekWebSseRelayState.emitFragmentContent(
    chunk: String,
    kind: String = currentFragmentType,
    mode: DeepSeekSegmentTextMode = DeepSeekSegmentTextMode.UNKNOWN,
) {
    when (kind) {
        "THINK" -> emitThinking(chunk)
        "RESPONSE" -> emitText(chunk, mode)
    }
}

private val FRAG_IDX_REGEX = Regex("""fragments/(-?\d+)/content""")
