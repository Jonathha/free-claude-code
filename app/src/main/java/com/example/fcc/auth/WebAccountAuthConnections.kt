package com.example.fcc.auth

internal fun WebAccountAuthManager.disconnectOpenAiImpl() {
        stopCallbackServer()
        configStore.update { cur ->
            cur.copy(
                openaiAccessToken = "",
                openaiRefreshToken = "",
                openaiAccountId = "",
                openaiEmail = "",
                openaiExpiresAt = 0L,
            )
        }
        _authState.value = WebAuthState.Idle
        logBuffer.info("OpenAI-OAuth", "Conta ChatGPT desconectada")
    }

internal fun WebAccountAuthManager.connectDeepSeekWebImpl(rawToken: String, accountLabel: String): Result<List<String>> {
        val clean = rawToken.trim()
        if (clean.isBlank()) {
            val msg = "Sessão DeepSeek Web inválida."
            _authState.value = WebAuthState.Failed(msg)
            return Result.failure(IllegalArgumentException(msg))
        }
        val models = listOf("deepseek-chat", "deepseek-reasoner")
        val label = accountLabel.trim().ifBlank { "Conta DeepSeek" }
        configStore.update { cur ->
            cur.copy(
                deepseekWebToken = clean,
                deepseekWebLabel = label,
                discoveredModels = cur.discoveredModels + ("deepseek_web" to models),
                model = "deepseek_web/deepseek-chat",
            )
        }
        _authState.value = WebAuthState.Connected("deepseek_web", label)
        logBuffer.info("DeepSeek-Web", "DeepSeek Web conectado ($label)")
        return Result.success(models)
    }

internal fun WebAccountAuthManager.disconnectDeepSeekWebImpl() {
        configStore.update { cur ->
            cur.copy(
                deepseekWebToken = "",
                deepseekWebLabel = "",
            )
        }
        _authState.value = WebAuthState.Idle
        logBuffer.info("DeepSeek-Web", "Conta DeepSeek Web desconectada")
    }
