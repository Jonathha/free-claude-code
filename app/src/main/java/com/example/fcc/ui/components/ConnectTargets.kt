package com.example.fcc.ui.components

enum class ConnectInitialTarget {
    CHOOSE,
    CHATGPT,
    GEMINI,
}

internal enum class ConnectStep {
    CHOOSE,
    CHATGPT_WEB,
    CHATGPT_DEVICE,
    GEMINI_WEB,
}

internal fun initialConnectStep(target: ConnectInitialTarget): ConnectStep = when (target) {
    ConnectInitialTarget.CHATGPT -> ConnectStep.CHATGPT_WEB
    ConnectInitialTarget.GEMINI -> ConnectStep.GEMINI_WEB
    ConnectInitialTarget.CHOOSE -> ConnectStep.CHOOSE
}
