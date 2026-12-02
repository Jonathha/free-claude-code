package com.example.fcc.ui.components

enum class ConnectInitialTarget {
    CHOOSE,
    CHATGPT,
    DEEPSEEK,
}

internal enum class ConnectStep {
    CHOOSE,
    CHATGPT_WEB,
    CHATGPT_DEVICE,
    DEEPSEEK_WEB,
}

internal fun initialConnectStep(target: ConnectInitialTarget): ConnectStep = when (target) {
    ConnectInitialTarget.CHATGPT -> ConnectStep.CHATGPT_WEB
    ConnectInitialTarget.DEEPSEEK -> ConnectStep.DEEPSEEK_WEB
    ConnectInitialTarget.CHOOSE -> ConnectStep.CHOOSE
}
