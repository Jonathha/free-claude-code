package com.example.fcc.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

open class FccViewModelGeminiAuth(application: Application) : FccViewModelDeviceAuth(application) {

    fun connectGeminiWithKey(rawKey: String) {
        viewModelScope.launch {
            val res = runtime.webAuthManager.connectGeminiWithKey(rawKey)
            res.onSuccess { models ->
                _statusBanner.value = "Gemini conectado (${models.size} modelos disponíveis)"
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Chave Gemini inválida."
            }
        }
    }

    fun connectDeepSeekWeb(rawToken: String, label: String) {
        val res = runtime.webAuthManager.connectDeepSeekWeb(rawToken, label)
        res.onSuccess {
            runtime.deepSeekWebBridge.warmUp()
            _statusBanner.value = "DeepSeek Web conectado (proxy em 2º plano)"
        }.onFailure { err ->
            _statusBanner.value = err.message ?: "Falha ao conectar DeepSeek Web."
        }
    }

    fun disconnectDeepSeekWeb() {
        runtime.webAuthManager.disconnectDeepSeekWeb()
        _statusBanner.value = "Conta DeepSeek Web desconectada"
    }

    fun attachDeepSeekBgHost(host: android.view.ViewGroup) {
        runtime.deepSeekWebBridge.attachHostContainer(host)
    }

    fun detachDeepSeekBgHost(host: android.view.ViewGroup) {
        runtime.deepSeekWebBridge.detachHostContainer(host)
    }

    fun disconnectOpenAi() {
        runtime.webAuthManager.disconnectOpenAi()
        _statusBanner.value = "Conta ChatGPT desconectada"
    }

    fun resetWebAuth() {
        devicePollJob?.cancel()
        runtime.webAuthManager.stopCallbackServer()
        runtime.webAuthManager.resetAuthState()
        _openAiPkceSession.value = null
        _openAiDeviceSession.value = null
    }
}
