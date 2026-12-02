package com.example.fcc.secrets

/**
 * Modelos puros (sem Android) do sistema de credenciais.
 *
 * Fluxo: a IA descreve a tela com [SecretRequestSpec] (ferramenta `request_secret`), o usuário
 * preenche, o valor vai direto para um [SecretStore] criptografado e a IA só recebe os NOMES.
 */

const val SECRET_MAX_VALUE_LENGTH = 4096

enum class SecretCharset(val wire: String, val description: String) {
    ANY("any", "qualquer caractere"),
    ALNUM("alnum", "letras e números"),
    HEX("hex", "hexadecimal (0-9, a-f)"),
    BASE64("base64", "base64"),
    URL_SAFE("url_safe", "letras, números, '-', '_', '.' e '~'"),
    DIGITS("digits", "apenas números");

    companion object {
        fun fromWire(raw: String): SecretCharset? = entries.firstOrNull { it.wire == raw.trim().lowercase() }
    }
}

/** Um campo da tela descrita pela IA. Todos os textos já chegam saneados pelo [SecretSpecParser]. */
data class SecretFieldSpec(
    /** Identificador em MAIÚSCULAS_COM_UNDERSCORE; vira o nome da credencial e o `{{secret:NOME}}`. */
    val name: String,
    val label: String,
    val hint: String = "",
    val placeholder: String = "",
    /** true = valor mascarado e redigido das saídas; false = texto comum (ex.: usuário, id público). */
    val secret: Boolean = true,
    val multiline: Boolean = false,
    val optional: Boolean = false,
    val prefix: String = "",
    val minLength: Int = 0,
    val maxLength: Int = SECRET_MAX_VALUE_LENGTH,
    val charset: SecretCharset = SecretCharset.ANY,
)

/** O pedido completo. Vive apenas em memória (broker): nunca vai para o chat nem para o histórico. */
data class SecretRequestSpec(
    val title: String,
    val message: String,
    val fields: List<SecretFieldSpec>,
    /** Hosts (https) onde a credencial pode ser usada via `fetch_url`. Ex.: `api.github.com`, `*.example.com`. */
    val hosts: List<String>,
    /** Reservado; permanece false porque o terminal atual não oferece isolamento para segredos. */
    val allowShell: Boolean,
    val submitLabel: String,
    /** Se true, mostra a tela mesmo que a credencial já exista (para trocar o valor). */
    val replace: Boolean,
)

data class StoredSecret(
    val name: String,
    val value: String,
    val prefix: String = "",
    val secret: Boolean,
    val hosts: List<String>,
    val allowShell: Boolean,
    val label: String,
    val updatedAtMs: Long,
) {
    override fun toString(): String =
        "StoredSecret(name=$name, value=[REDACTED], prefix=[REDACTED], secret=$secret, hosts=$hosts, allowShell=$allowShell, label=$label, updatedAtMs=$updatedAtMs)"
}

/** Visão sem valor, segura para mostrar à IA e à interface. */
data class SecretMeta(
    val name: String,
    val label: String,
    val secret: Boolean,
    val hosts: List<String>,
    val allowShell: Boolean,
    val updatedAtMs: Long,
)

fun StoredSecret.toMeta() = SecretMeta(name, label, secret, hosts, allowShell, updatedAtMs)

interface SecretStore {
    fun get(name: String): StoredSecret?
    fun metas(): List<SecretMeta>
    fun putAll(entries: List<StoredSecret>)
    fun remove(name: String): Boolean

    /** Pares (nome, valor) das credenciais marcadas como secretas, para redação de saídas. */
    fun secretValues(): List<Pair<String, String>>
}
