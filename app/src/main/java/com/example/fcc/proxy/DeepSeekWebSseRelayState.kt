package com.example.fcc.proxy

import com.example.fcc.auth.DeepSeekWebTerminal
import com.example.fcc.auth.DeepSeekTerminalScanner
import com.example.fcc.auth.DeepSeekWebSearch
import java.util.UUID

internal class DeepSeekWebSseRelayState(
    val requestedModel: String,
    val terminal: DeepSeekWebTerminal?,
    val emitLine: suspend (String) -> Unit,
) {
    val msgId = "msg_${UUID.randomUUID().toString().take(14)}"
    val webSearch = DeepSeekWebSearch()
    var blockIdx = -1
    var activeKind: String? = null
    var currentFragmentType = "RESPONSE"
    var searchTriggered = false
    var answerStarted = false
    val fragmentTypes = mutableListOf<String>()
    var requireResponseContent = false
    var receivedResponseContent = false
    var hideNativeThinking = false
    var deferSegmentFinish = false
    val segment = DeepSeekWebSegment()
    var started = false
    var finished = false
    var estimatedOutTokens = 0
    val terminalScanner: DeepSeekTerminalScanner? by lazy {
        if (terminal != null || hideNativeThinking) DeepSeekTerminalScanner(DeepSeekWebTerminal.MAX_FRAME_LENGTH) else null
    }

    var streamErrorMessage: String? = null

    val collectedText = StringBuilder()
    val collectedThinking = StringBuilder()
    var onFinishedNormally: (() -> Unit)? = null
}
