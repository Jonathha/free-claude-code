package com.example.fcc.auth

internal sealed interface DeepSeekStreamEvent {
    data object Open : DeepSeekStreamEvent
    data class Line(val line: String) : DeepSeekStreamEvent
    data object Done : DeepSeekStreamEvent
    data class Error(val message: String, val isAuthError: Boolean = false) : DeepSeekStreamEvent
}
