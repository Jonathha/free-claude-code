package com.example.fcc.ui.screens

import com.example.fcc.model.FccConfig

internal fun RuntimeSettingsFormState.applyTo(
    config: FccConfig,
    onSaveRuntime: (port: Int, authEnabled: Boolean, authToken: String, rateLimit: Int, rateWindow: Int, maxConc: Int, maxAttempts: Int, readTimeout: Double) -> Unit,
) {
    onSaveRuntime(
        portStr.toIntOrNull() ?: config.port,
        authEnabled,
        authToken.trim().ifBlank { "freecc" },
        rateLimitStr.toIntOrNull() ?: config.providerRateLimit,
        rateWindowStr.toIntOrNull() ?: config.providerRateWindow,
        concStr.toIntOrNull() ?: config.providerMaxConcurrency,
        attemptsStr.toIntOrNull() ?: config.providerMaxAttempts,
        timeoutStr.toDoubleOrNull() ?: config.httpReadTimeoutSec,
    )
}
