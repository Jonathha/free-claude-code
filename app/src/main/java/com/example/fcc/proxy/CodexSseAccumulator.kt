package com.example.fcc.proxy

internal data class PendingCodexCall(
    val callId: String,
    val name: String,
    val args: StringBuilder = StringBuilder(),
)

internal class CodexSseAccumulator {
    val textBuf = StringBuilder()
    val thinkBuf = StringBuilder()
    val toolCallsByItemId = linkedMapOf<String, PendingCodexCall>()
    val completedToolCalls = mutableListOf<Triple<String, String, String>>()
    var inTok = 0
    var outTok = 0

    fun consume(rawSse: String) {
        for (line in rawSse.lineSequence()) {
            if (!line.startsWith("data:")) continue
            val data = line.removePrefix("data:").trim()
            if (data.isBlank() || data == "[DONE]") continue
            val obj = runCatching { WireTranslators.parseObject(data) }.getOrNull() ?: continue
            consumeEvent(obj)
        }
        toolCallsByItemId.values.forEach { pending ->
            completedToolCalls += Triple(pending.callId, pending.name, pending.args.toString().ifBlank { "{}" })
        }
    }
}
