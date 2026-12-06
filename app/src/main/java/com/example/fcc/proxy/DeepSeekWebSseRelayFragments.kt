package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal suspend fun DeepSeekWebSseRelayState.applyPrimitivePatch(p: String?, v: JsonPrimitive, rootKeys: Set<String>) {
    val text = v.content
    if (text.isEmpty()) return
    when {
        p == "response/thinking_content" || p == "thinking_content" -> {
            currentFragmentType = "THINK"
            emitThinking(text)
        }
        p == "response/content" || p == "content" -> {
            currentFragmentType = "RESPONSE"
            answerStarted = true
            emitText(text)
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
            emitFragmentContent(text)
        }
        p == null && "v" in rootKeys -> {
            if (!searchTriggered || answerStarted) emitFragmentContent(text)
        }
    }
}

internal suspend fun DeepSeekWebSseRelayState.handleFragmentsArray(frags: JsonArray) {
    for (el in frags) {
        val frag = el as? JsonObject ?: continue
        val fType = frag["type"]?.jsonPrimitiveOrNull()?.contentOrNull?.uppercase()
        if (fType != null) {
            currentFragmentType = fType
            fragmentTypes += fType
            if (fType == "RESPONSE") answerStarted = true
        }
        val content = frag["content"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
        if (content.isNotEmpty()) emitFragmentContent(content)
    }
}

/** Apenas conteúdo de resposta e raciocínio pode entrar no chat. */
internal suspend fun DeepSeekWebSseRelayState.emitFragmentContent(chunk: String, kind: String = currentFragmentType) {
    when (kind) {
        "THINK" -> emitThinking(chunk)
        "RESPONSE" -> emitText(chunk)
    }
}

private val FRAG_IDX_REGEX = Regex("""fragments/(-?\d+)/content""")
