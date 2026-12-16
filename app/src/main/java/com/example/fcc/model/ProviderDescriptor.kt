package com.example.fcc.model

import com.example.fcc.model.FccConfig

data class ProviderDescriptor(
    val providerId: String,
    val displayName: String,
    val websiteUrl: String,
    val logoFilename: String,
    val authKind: ProviderAuthKind = ProviderAuthKind.CONFIGURATION,
    val credentialEnv: String? = null,
    val credentialUrl: String? = null,
    val staticCredential: String? = null,
    val defaultBaseUrl: String? = null,
    val baseUrlEditable: Boolean = false,
    val localProbePath: String? = null,
    val nativeMessagesPassthrough: Boolean = false,
    val apiFormat: ProviderApiFormat = ProviderApiFormat.OPENAI_CHAT,
    val requiresExtraField: String? = null,
    val extraFieldLabel: String? = null,
    val androidNote: String? = null,
) {
    val isLocal: Boolean get() = localProbePath != null

    fun isConfigured(config: FccConfig): Boolean {
        if (authKind == ProviderAuthKind.CONNECTED_ACCOUNT) {
            return config.apiKeysFor(providerId).isNotEmpty()
        }
        if (isLocal) {
            return config.baseUrlFor(providerId).isNotBlank()
        }
        val hasKeys = if (staticCredential != null) true else config.apiKeysFor(providerId).isNotEmpty()
        val hasBase = !baseUrlEditable || config.baseUrlFor(providerId).isNotBlank()
        val hasExtra = requiresExtraField == null ||
            !config.providerExtraSettings[requiresExtraField].isNullOrBlank()
        return hasKeys && hasBase && hasExtra
    }
}
