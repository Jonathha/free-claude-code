package com.example.fcc.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun WebAccountAuthManager.connectGeminiWithKeyImpl(rawKey: String): Result<List<String>> = withContext(Dispatchers.IO) {
        val clean = rawKey.trim()
        if (clean.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Cole uma chave válida do Google AI Studio."))
        }
        _authState.value = WebAuthState.InProgress("Validando conta Gemini...")
        val previousKeys = configStore.current().providerApiKeys["gemini"]
        configStore.update { cur ->
            val mergedKeys = (listOf(clean) + cur.apiKeysFor("gemini").filterNot { it == clean })
            cur.copy(
                providerApiKeys = cur.providerApiKeys + ("gemini" to mergedKeys),
            )
        }
        val modelsRes = providerClient.fetchModels("gemini")
        return@withContext if (modelsRes.isSuccess) {
            val models = modelsRes.getOrDefault(emptyList())
            val preferred = models.firstOrNull { it == "gemini-2.5-flash" }
                ?: models.firstOrNull { it.contains("2.5-flash") }
                ?: models.firstOrNull { it.contains("flash") }
                ?: "gemini-2.5-flash"
            configStore.update { cur ->
                cur.copy(
                    discoveredModels = if (models.isNotEmpty()) cur.discoveredModels + ("gemini" to models) else cur.discoveredModels,
                    model = "gemini/$preferred",
                )
            }
            _authState.value = WebAuthState.Connected("gemini", "Gemini ($preferred)")
            logBuffer.info("Gemini", "Conta Gemini conectada (${models.size} modelos)")
            Result.success(models)
        } else {
            configStore.update { cur ->
                val restored = if (previousKeys == null) {
                    cur.providerApiKeys - "gemini"
                } else {
                    cur.providerApiKeys + ("gemini" to previousKeys)
                }
                cur.copy(providerApiKeys = restored)
            }
            val err = modelsRes.exceptionOrNull()?.message ?: "Não foi possível validar a chave Gemini."
            _authState.value = WebAuthState.Failed(err)
            Result.failure(IllegalStateException(err))
        }
    }
