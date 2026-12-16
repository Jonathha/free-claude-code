package com.example.fcc.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun WebAccountAuthManager.handleOpenAiCallbackUrlImpl(url: String): Result<String> = withContext(Dispatchers.IO) {
        val session = activePkce ?: return@withContext Result.failure(IllegalStateException("Sessão OAuth expirada."))
        val query = url.substringAfter('?', "")
        val params = query.split('&').mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) null
            else java.net.URLDecoder.decode(pair.substring(0, idx), "UTF-8") to
                java.net.URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
        }.toMap()

        val err = params["error_description"] ?: params["error"]
        if (!err.isNullOrBlank()) {
            _authState.value = WebAuthState.Failed(err)
            stopCallbackServer()
            return@withContext Result.failure(IllegalStateException(err))
        }
        if (params["state"] != session.state) {
            val msg = "Estado OAuth inválido. Tente novamente."
            _authState.value = WebAuthState.Failed(msg)
            stopCallbackServer()
            return@withContext Result.failure(IllegalStateException(msg))
        }
        val code = params["code"].orEmpty()
        if (code.isBlank()) {
            val msg = "Código de autorização ausente."
            _authState.value = WebAuthState.Failed(msg)
            stopCallbackServer()
            return@withContext Result.failure(IllegalStateException(msg))
        }

        _authState.value = WebAuthState.InProgress("Finalizando conexão com o ChatGPT...")
        val res = exchangeOpenAiGrant(code, session.redirectUri, session.codeVerifier)
        stopCallbackServer()
        res
    }
