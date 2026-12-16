package com.example.fcc.ui

import android.app.Application

open class FccViewModelRuntimeSettings(application: Application) : FccViewModelProviderConfig(application) {

    fun updateRuntimeSettings(
        port: Int,
        authEnabled: Boolean,
        authToken: String,
        rateLimit: Int,
        rateWindow: Int,
        maxConcurrency: Int,
        maxAttempts: Int,
        readTimeoutSec: Double,
    ) {
        runtime.configStore.update { cur ->
            cur.copy(
                port = port.coerceIn(1024, 65535),
                proxyAuthEnabled = authEnabled,
                proxyAuthToken = authToken,
                providerRateLimit = rateLimit.coerceIn(0, 1000),
                providerRateWindow = rateWindow.coerceIn(1, 3600),
                providerMaxConcurrency = maxConcurrency.coerceIn(1, 32),
                providerMaxAttempts = maxAttempts.coerceIn(1, 10),
                httpReadTimeoutSec = readTimeoutSec.coerceIn(5.0, 600.0),
            )
        }
        _statusBanner.value = "Configurações do proxy salvas"
    }
}
