package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.longOrNull

internal enum class DeepSeekSegmentEnd { WEB_FINISHED, STOP, LENGTH, OTHER }
internal enum class DeepSeekSegmentTextMode { APPEND, SNAPSHOT, UNKNOWN }

/** Wire state for the same assistant message, independent of HTTP segment IDs and UI blocks. */
internal class DeepSeekWebSegment {
    var end: DeepSeekSegmentEnd? = null
        private set
    var messageId: Long? = null
        private set
    private val rawAnswer = StringBuilder()
    var implicitAppend = false
    var hasPendingFragment: Boolean? = null
    var resumed = false
        private set

    var hasNewText = false
        private set

    fun beginContinuation() {
        resumed = true
        end = null
        implicitAppend = false
        hasPendingFragment = null
        hasNewText = false
    }

    fun signal(value: DeepSeekSegmentEnd) {
        if (end == null || end == DeepSeekSegmentEnd.WEB_FINISHED) end = value
    }

    fun acceptIdentity(root: JsonObject): Boolean =
        acceptMessageId(root["response_message_id"]?.jsonPrimitiveOrNull()?.longOrNull)

    fun acceptMessageId(value: Long?): Boolean {
        if (value == null) return true
        val original = messageId
        if (value <= 0 || (original != null && original != value)) return false
        messageId = value
        return true
    }

    /** Recover only a suffix of the exact response already received, never a replacement. */
    fun confirmedSuffix(remoteText: String): String? =
        remoteText.takeIf { it.isNotBlank() && it.startsWith(rawAnswer) }?.substring(rawAnswer.length)

    fun acceptText(text: String, mode: DeepSeekSegmentTextMode): String? {
        if (text.isEmpty()) return text
        val next = if (!resumed || mode == DeepSeekSegmentTextMode.APPEND) text
        else if (mode == DeepSeekSegmentTextMode.SNAPSHOT && text.startsWith(rawAnswer)) {
            text.substring(rawAnswer.length)
        } else return null
        if (next.isNotEmpty()) hasNewText = true
        rawAnswer.append(next)
        return next
    }
}

internal suspend fun DeepSeekWebSseRelayState.signalSegmentEnd(end: DeepSeekSegmentEnd): Boolean {
    if (deferSegmentFinish) {
        segment.signal(end)
        return true
    }
    if (end == DeepSeekSegmentEnd.LENGTH || end == DeepSeekSegmentEnd.OTHER) {
        streamErrorMessage = "Resposta do DeepSeek Web incompleta; não foi possível confirmar a continuação."
        return false
    }
    finish(allowTerminalCall = true)
    return false
}
