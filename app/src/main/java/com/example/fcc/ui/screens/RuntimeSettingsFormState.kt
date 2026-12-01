package com.example.fcc.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.fcc.model.FccConfig

internal class RuntimeSettingsFormState(
    val portStr: String,
    val onPortChange: (String) -> Unit,
    val authEnabled: Boolean,
    val onAuthEnabledChange: (Boolean) -> Unit,
    val authToken: String,
    val onAuthTokenChange: (String) -> Unit,
    val rateLimitStr: String,
    val onRateLimitChange: (String) -> Unit,
    val rateWindowStr: String,
    val onRateWindowChange: (String) -> Unit,
    val concStr: String,
    val onConcChange: (String) -> Unit,
    val attemptsStr: String,
    val onAttemptsChange: (String) -> Unit,
    val timeoutStr: String,
    val onTimeoutChange: (String) -> Unit,
)

@Composable
internal fun rememberRuntimeSettingsFormState(config: FccConfig): RuntimeSettingsFormState {
    var portStr by remember(config.port) { mutableStateOf(config.port.toString()) }
    var authEnabled by remember(config.proxyAuthEnabled) { mutableStateOf(config.proxyAuthEnabled) }
    var authToken by remember(config.proxyAuthToken) { mutableStateOf(config.proxyAuthToken) }
    var rateLimitStr by remember(config.providerRateLimit) { mutableStateOf(config.providerRateLimit.toString()) }
    var rateWindowStr by remember(config.providerRateWindow) { mutableStateOf(config.providerRateWindow.toString()) }
    var concStr by remember(config.providerMaxConcurrency) { mutableStateOf(config.providerMaxConcurrency.toString()) }
    var attemptsStr by remember(config.providerMaxAttempts) { mutableStateOf(config.providerMaxAttempts.toString()) }
    var timeoutStr by remember(config.httpReadTimeoutSec) { mutableStateOf(config.httpReadTimeoutSec.toInt().toString()) }
    return RuntimeSettingsFormState(
        portStr, { portStr = it },
        authEnabled, { authEnabled = it },
        authToken, { authToken = it },
        rateLimitStr, { rateLimitStr = it },
        rateWindowStr, { rateWindowStr = it },
        concStr, { concStr = it },
        attemptsStr, { attemptsStr = it },
        timeoutStr, { timeoutStr = it },
    )
}
