package com.example.fcc.ui

import android.app.Application
import com.example.fcc.model.CustomProviderDef

open class FccViewModelProviderConfig(application: Application) : FccViewModelGeminiAuth(application) {

    fun updateProviderCredentials(
        providerId: String,
        apiKeys: List<String>,
        baseUrl: String?,
        proxyUrl: String?,
        extraFieldKey: String? = null,
        extraFieldValue: String? = null,
    ) {
        runtime.configStore.update { cur ->
            val nextKeys = if (apiKeys.isEmpty()) {
                cur.providerApiKeys - providerId
            } else {
                cur.providerApiKeys + (providerId to apiKeys)
            }
            val nextBase = if (baseUrl.isNullOrBlank()) {
                cur.providerBaseUrls - providerId
            } else {
                cur.providerBaseUrls + (providerId to baseUrl.trim())
            }
            val nextProxy = if (proxyUrl.isNullOrBlank()) {
                cur.providerProxies - providerId
            } else {
                cur.providerProxies + (providerId to proxyUrl.trim())
            }
            val nextExtra = if (extraFieldKey != null) {
                if (extraFieldValue.isNullOrBlank()) cur.providerExtraSettings - extraFieldKey
                else cur.providerExtraSettings + (extraFieldKey to extraFieldValue.trim())
            } else {
                cur.providerExtraSettings
            }
            cur.copy(
                providerApiKeys = nextKeys,
                providerBaseUrls = nextBase,
                providerProxies = nextProxy,
                providerExtraSettings = nextExtra,
            )
        }
        runtime.logBuffer.info("Config", "Credenciais salvas para $providerId (${apiKeys.size} chave(s))")
    }

    fun upsertCustomProvider(def: CustomProviderDef) {
        runtime.configStore.update { cur ->
            val filtered = cur.customProviders.filterNot { it.providerId == def.providerId }
            cur.copy(customProviders = filtered + def)
        }
        runtime.logBuffer.info("Config", "Provedor customizado salvo: ${def.providerId}")
    }

    fun deleteCustomProvider(providerId: String) {
        runtime.configStore.update { cur ->
            cur.copy(customProviders = cur.customProviders.filterNot { it.providerId == providerId })
        }
        runtime.logBuffer.info("Config", "Provedor customizado removido: $providerId")
    }
}
