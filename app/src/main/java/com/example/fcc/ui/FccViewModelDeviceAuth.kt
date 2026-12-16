package com.example.fcc.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

open class FccViewModelDeviceAuth(application: Application) : FccViewModelAuth(application) {

    fun requestOpenAiDeviceCode() {
        devicePollJob?.cancel()
        runtime.webAuthManager.resetAuthState()
        viewModelScope.launch {
            val res = runtime.webAuthManager.requestOpenAiDeviceCode()
            res.onSuccess { session ->
                _openAiDeviceSession.value = session
                devicePollJob = launch {
                    val outcome = runtime.webAuthManager.pollOpenAiDeviceGrant(session)
                    outcome.onSuccess { label ->
                        _openAiDeviceSession.value = null
                        _openAiPkceSession.value = null
                        _statusBanner.value = "ChatGPT conectado: $label"
                    }.onFailure { err ->
                        _statusBanner.value = err.message ?: "Código expirado."
                    }
                }
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Erro ao gerar código de dispositivo."
            }
        }
    }
}
