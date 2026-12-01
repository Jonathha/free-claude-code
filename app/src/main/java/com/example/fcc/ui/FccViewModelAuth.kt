package com.example.fcc.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.fcc.auth.OpenAiDeviceCodeSession
import com.example.fcc.auth.OpenAiPkceSession
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

open class FccViewModelAuth(application: Application) : FccViewModelConversationDelete(application) {

    internal val _openAiPkceSession = MutableStateFlow<OpenAiPkceSession?>(null)
    val openAiPkceSession: StateFlow<OpenAiPkceSession?> = _openAiPkceSession.asStateFlow()

    internal val _openAiDeviceSession = MutableStateFlow<OpenAiDeviceCodeSession?>(null)
    val openAiDeviceSession: StateFlow<OpenAiDeviceCodeSession?> = _openAiDeviceSession.asStateFlow()

    internal var devicePollJob: Job? = null

    fun startOpenAiWebLogin() {
        runtime.webAuthManager.resetAuthState()
        _openAiDeviceSession.value = null
        val session = runtime.webAuthManager.startOpenAiPkceSession { callbackUrl ->
            handleOpenAiCallbackUrl(callbackUrl)
        }
        _openAiPkceSession.value = session
    }

    fun handleOpenAiCallbackUrl(url: String) {
        viewModelScope.launch {
            val res = runtime.webAuthManager.handleOpenAiCallbackUrl(url)
            res.onSuccess { label ->
                _openAiPkceSession.value = null
                _statusBanner.value = "ChatGPT conectado: $label"
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Falha ao conectar ChatGPT."
            }
        }
    }
}
