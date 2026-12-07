package com.example.fcc.proxy

import com.example.fcc.agent.DEEPSEEK_TOOL_FORMAT_REJECTED
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal suspend fun DeepSeekWebSseRelayState.finish(
    allowTerminalCall: Boolean = false, lengthReached: Boolean = false,
) {
    if (finished) return
    finished = true
    if (requireResponseContent && !receivedResponseContent && streamErrorMessage == null) {
        streamErrorMessage = "O DeepSeek não retornou conteúdo da mensagem editada."
        return
    }
    if (lengthReached && (allowTerminalCall || terminalScanner?.hasFrameState == true ||
            segment.end != DeepSeekSegmentEnd.LENGTH || !segment.hasNewText)) {
        streamErrorMessage = "Não foi possível confirmar a continuação do DeepSeek."
        return
    }
    if ((allowTerminalCall || lengthReached) && streamErrorMessage == null) onFinishedNormally?.invoke()
    if (!started) start()
    val scanner = terminalScanner
    scanner?.finish()?.takeIf { it.isNotEmpty() }?.let { emitVisibleText(it) }
    val frame = scanner?.completedFrame
    val terminalArgs = if (allowTerminalCall && scanner?.invalidFrame == false) {
        frame?.let { terminal?.parseCall(it) }
    } else null
    val rejected = (frame != null || scanner?.invalidFrame == true) && terminalArgs == null
    val canRepair = rejected && allowTerminalCall && streamErrorMessage == null && terminal?.allowToolFormatRepair == true
    if (rejected && !canRepair) {
        val separator = if (collectedText.isNotBlank()) "\n\n" else ""
        emitVisibleText(separator + "Não consegui concluir essa etapa: a chamada da ferramenta veio inválida ou incompleta. Ela não foi executada. Tente novamente.")
    }
    if (activeKind != null && blockIdx >= 0) emitBlockStop()
    if (terminalArgs != null) emitTerminalCall(terminalArgs.name, terminalArgs.arguments)
    val deltaJson = buildJsonObject {
        put("type", "message_delta")
        put("delta", buildJsonObject {
            put("stop_reason", when {
                terminalArgs != null -> "tool_use"
                lengthReached -> "max_tokens"
                else -> "end_turn"
            })
            put("stop_sequence", kotlinx.serialization.json.JsonNull)
            if (canRepair) put(DEEPSEEK_TOOL_FORMAT_REJECTED, true)
        })
        put("usage", buildJsonObject { put("output_tokens", estimatedOutTokens) })
    }
    emitLine("event: message_delta\ndata: $deltaJson\n\n")
    emitLine("event: message_stop\ndata: {\"type\":\"message_stop\"}\n\n")
}
