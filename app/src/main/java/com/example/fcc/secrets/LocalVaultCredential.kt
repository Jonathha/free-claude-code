package com.example.fcc.secrets

internal fun localVaultCredential(name: String, host: String, value: String): StoredSecret {
    val canonicalName = requireNotNull(SecretSpecParser.canonicalFieldName(name)) {
        "Use letras, números ou _, começando por uma letra."
    }
    val canonicalHost = host.trim().lowercase()
    require(canonicalHost.isEmpty() || SecretSpecParser.isValidHostRule(canonicalHost)) {
        "Informe apenas o host exato, sem https://, porta ou caminho."
    }
    require(value.isNotBlank() && value.length <= SECRET_MAX_VALUE_LENGTH) {
        "Informe uma chave válida de até $SECRET_MAX_VALUE_LENGTH caracteres."
    }
    return StoredSecret(
        name = canonicalName,
        value = value,
        secret = true,
        hosts = listOfNotNull(canonicalHost.takeIf { it.isNotEmpty() }),
        allowShell = false,
        label = canonicalName,
        updatedAtMs = System.currentTimeMillis(),
    )
}
