package com.example.fcc.auth

data class OpenAiPkceSession(
    val authUrl: String,
    val redirectUri: String,
    val codeVerifier: String,
    val state: String,
)

data class OpenAiDeviceCodeSession(
    val verificationUrl: String,
    val userCode: String,
    val deviceAuthId: String,
    val intervalSec: Long,
    val expiresAtEpochSec: Long,
)

sealed interface WebAuthState {
    data object Idle : WebAuthState
    data class InProgress(val message: String) : WebAuthState
    data class Connected(val providerId: String, val accountLabel: String) : WebAuthState
    data class Failed(val message: String) : WebAuthState
}
