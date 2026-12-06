package com.example.fcc.secrets

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

data class SecretSpecParseResult(
    val spec: SecretRequestSpec? = null,
    val error: String? = null,
)

object SecretSpecParser {
    private val namePattern = Regex("[A-Z][A-Z0-9_]{0,63}")
    private val hostLabelPattern = Regex("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")
    private val SENSITIVE_NAME_PATTERN = Regex("(TOKEN|SECRET|PASSWORD|PASS|API_KEY|PRIVATE|COOKIE|CREDENTIAL|AUTH)")

    fun parse(args: JsonObject): SecretSpecParseResult = runCatching {
        val title = clean(args.string("title"), 64).ifBlank { "Credencial necessária" }
        val message = clean(args.string("message"), 500, true)
        val rawFields = args["fields"]?.jsonArray
            ?: error("O pedido precisa conter a lista 'fields'.")
        require(rawFields.isNotEmpty() && rawFields.size <= 8) {
            "Informe entre 1 e 8 campos."
        }

        val fields = rawFields.map { raw ->
            val field = raw.jsonObject
            val name = canonicalFieldName(field.string("name"))
                ?: error("Identificador de campo inválido.")
            val label = clean(field.string("label"), 64).ifBlank { name }
            val charset = SecretCharset.fromWire(field.string("charset").ifBlank { "any" })
                ?: error("Formato de campo inválido.")
            val minLength = field.int("min_length", 0).coerceIn(0, SECRET_MAX_VALUE_LENGTH)
            val maxLength = field.int("max_length", SECRET_MAX_VALUE_LENGTH)
                .coerceIn(1, SECRET_MAX_VALUE_LENGTH)
            require(minLength <= maxLength) { "Limite de tamanho inválido no campo $name." }
            SecretFieldSpec(
                name = name,
                label = label,
                hint = clean(field.string("hint"), 160),
                placeholder = clean(field.string("placeholder"), 100),
                secret = field.bool("secret", true) ||
                    SENSITIVE_NAME_PATTERN.containsMatchIn(name),
                multiline = field.bool("multiline", false),
                optional = field.bool("optional", false),
                prefix = clean(field.string("prefix"), 32),
                minLength = minLength,
                maxLength = maxLength,
                charset = charset,
            )
        }
        require(fields.map { it.name }.distinct().size == fields.size) {
            "Os nomes dos campos precisam ser únicos."
        }

        val rawHosts = args["hosts"]?.jsonArray.orEmpty()
        require(rawHosts.size <= 12) { "O limite é de 12 hosts autorizados." }
        val hosts = rawHosts.mapIndexed { index, raw ->
            val host = (raw as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull.orEmpty().trim().lowercase()
            require(isValidHostRule(host)) {
                "Host autorizado inválido em hosts[$index]. Informe apenas o domínio exato, " +
                    "sem https://, porta, caminho ou curinga (por exemplo: api.github.com). " +
                    "Corrija hosts e execute request_secret novamente; nenhum formulário foi aberto."
            }
            host
        }.distinct()

        SecretRequestSpec(
            title = title,
            message = message,
            fields = fields,
            hosts = hosts,
            // Shell irrestrito consegue ler variáveis de ambiente e exfiltrar valores.
            // A autorização para terminal permanece desativada até existir isolamento real.
            allowShell = false,
            submitLabel = clean(args.string("submit_label"), 32).ifBlank { "Salvar credencial" },
            replace = args.bool("replace", false),
        )
    }.fold(
        onSuccess = { SecretSpecParseResult(spec = it) },
        onFailure = { SecretSpecParseResult(error = it.message ?: "Pedido de credencial inválido.") },
    )

    internal fun canonicalFieldName(raw: String): String? =
        raw.trim().uppercase().takeIf(namePattern::matches)

    internal fun isValidHostRule(rule: String): Boolean {
        val host = rule
        if (host.isBlank() || host.length > 253 || host.endsWith(".")) return false
        return host.split('.').all { label ->
            label.length in 1..63 && hostLabelPattern.matches(label)
        }
    }

    private fun JsonObject.string(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun JsonObject.bool(key: String, default: Boolean): Boolean =
        (this[key] as? JsonPrimitive)?.booleanOrNull ?: default

    private fun JsonObject.int(key: String, default: Int): Int =
        (this[key] as? JsonPrimitive)?.intOrNull ?: default

    private fun clean(value: String, max: Int, multiline: Boolean = false): String =
        SecretText.clean(value, max, multiline)
}
