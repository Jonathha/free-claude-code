package com.example.fcc.secrets

import java.net.URI

data class SecretHttpRequest(
    val url: String,
    val headers: Map<String, String>,
    val body: String?,
) {
    override fun toString(): String =
        "SecretHttpRequest(url=$url, headers=[REDACTED], body=[REDACTED])"
}

data class SecretInjectionResult(
    val request: SecretHttpRequest? = null,
    val error: String? = null,
)

class SecretInjector(private val store: SecretStore) {
    private val placeholder = Regex("\\{\\{secret:([A-Z][A-Z0-9_]{0,63})}}")

    fun resolveHttp(
        url: String,
        headers: Map<String, String>,
        body: String?,
    ): SecretInjectionResult = runCatching {
        val uri = URI(url)
        require(uri.scheme.equals("https", ignoreCase = true)) {
            "Credenciais só podem ser usadas em conexões HTTPS."
        }
        val host = uri.host?.lowercase() ?: error("Host da requisição inválido.")
        require(uri.userInfo == null) { "URL com usuário/senha não é permitida." }
        require(uri.port == -1 || uri.port == 443) {
            "Credenciais só podem ser enviadas pela porta HTTPS padrão."
        }

        fun inject(input: String): String = placeholder.replace(input) { match ->
            val name = match.groupValues[1]
            val secret = store.get(name) ?: error("A credencial '$name' não está cadastrada.")
            require(secret.hosts.any { hostMatches(it, host) }) {
                "A credencial '$name' não está autorizada para este host."
            }
            secret.prefix + secret.value
        }

        SecretHttpRequest(
            url = url,
            headers = headers.mapValues { (_, value) -> inject(value) },
            body = body?.let(::inject),
        )
    }.fold(
        onSuccess = { SecretInjectionResult(request = it) },
        onFailure = { SecretInjectionResult(error = it.message ?: "Não foi possível autorizar a credencial.") },
    )

    private fun hostMatches(allowed: String, actual: String): Boolean {
        val rule = allowed.trim().lowercase()
        return if (rule.startsWith("*.")) {
            val suffix = rule.removePrefix("*.")
            actual != suffix && actual.endsWith(".$suffix")
        } else {
            actual == rule
        }
    }
}
