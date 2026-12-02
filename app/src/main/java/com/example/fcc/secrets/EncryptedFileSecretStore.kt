package com.example.fcc.secrets

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Cofre local criptografado. O arquivo contém somente IV + ciphertext; a chave AES nunca sai
 * do Android Keystore. Erros de autenticação/descriptografia são propagados, nunca tratados como
 * um cofre vazio (o que poderia sobrescrever credenciais existentes).
 */
class EncryptedFileSecretStore(context: Context) : SecretStore {
    private val file = File(context.noBackupFilesDir, FILE_NAME)
    private val temporaryFile = File(context.noBackupFilesDir, "$FILE_NAME.tmp")
    private val lock = Any()

    init {
        // Um processo encerrado durante a gravação pode deixar apenas o temporário criptografado.
        // Ele nunca representa uma credencial confirmada e é descartado na próxima inicialização.
        if (temporaryFile.exists()) temporaryFile.delete()
    }

    override fun get(name: String): StoredSecret? = synchronized(lock) {
        readAll()[name]
    }

    override fun metas(): List<SecretMeta> = synchronized(lock) {
        readAll().values.map(StoredSecret::toMeta).sortedBy { it.name }
    }

    override fun putAll(entries: List<StoredSecret>) = synchronized(lock) {
        require(entries.isNotEmpty()) { "Nenhuma credencial para salvar." }
        val current = readAll()
        entries.forEach { entry ->
            require(NAME_PATTERN.matches(entry.name)) { "Nome de credencial inválido." }
            require(entry.value.isNotEmpty() && entry.value.length <= SECRET_MAX_VALUE_LENGTH) {
                "Valor de credencial inválido."
            }
            current[entry.name] = entry
        }
        writeAll(current)
    }

    override fun remove(name: String): Boolean = synchronized(lock) {
        val current = readAll()
        if (current.remove(name) == null) return@synchronized false
        if (current.isEmpty()) {
            if (file.exists() && !file.delete()) {
                throw IllegalStateException("Não foi possível remover o arquivo vazio do cofre.")
            }
        } else {
            writeAll(current)
        }
        true
    }

    override fun secretValues(): List<Pair<String, String>> = synchronized(lock) {
        readAll().values.asSequence()
            .filter { it.secret && it.value.isNotEmpty() }
            .flatMap { entry ->
                sequence {
                    yield(entry.name to entry.value)
                    if (entry.prefix.isNotEmpty()) {
                        yield(entry.name to (entry.prefix + entry.value))
                    }
                }
            }
            .sortedByDescending { it.second.length }
            .toList()
    }

    private fun readAll(): LinkedHashMap<String, StoredSecret> {
        if (!file.exists()) return linkedMapOf()
        val encrypted = file.readBytes()
        require(encrypted.size > IV_LENGTH + TAG_LENGTH_BYTES) { "Arquivo do cofre inválido." }
        val iv = encrypted.copyOfRange(0, IV_LENGTH)
        val ciphertext = encrypted.copyOfRange(IV_LENGTH, encrypted.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(AAD.toByteArray(Charsets.UTF_8))
        val plain = cipher.doFinal(ciphertext).toString(Charsets.UTF_8)
        val root = JSONObject(plain)
        require(root.optInt("version") == FORMAT_VERSION) { "Versão do cofre não suportada." }
        val array = root.getJSONArray("entries")
        val result = linkedMapOf<String, StoredSecret>()
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            val name = item.getString("name")
            require(NAME_PATTERN.matches(name)) { "Nome inválido no cofre." }
            val hostsJson = item.optJSONArray("hosts") ?: JSONArray()
            val hosts = (0 until hostsJson.length()).map { hostsJson.getString(it) }
            result[name] = StoredSecret(
                name = name,
                value = item.getString("value"),
                prefix = item.optString("prefix", ""),
                secret = item.optBoolean("secret", true),
                hosts = hosts,
                allowShell = item.optBoolean("allowShell", false),
                label = item.optString("label", name),
                updatedAtMs = item.optLong("updatedAtMs", 0L),
            )
        }
        return result
    }

    private fun writeAll(entries: Map<String, StoredSecret>) {
        val array = JSONArray()
        entries.values.forEach { entry ->
            array.put(JSONObject()
                .put("name", entry.name)
                .put("value", entry.value)
                .put("prefix", entry.prefix)
                .put("secret", entry.secret)
                .put("hosts", JSONArray(entry.hosts))
                .put("allowShell", entry.allowShell)
                .put("label", entry.label)
                .put("updatedAtMs", entry.updatedAtMs))
        }
        val plain = JSONObject()
            .put("version", FORMAT_VERSION)
            .put("entries", array)
            .toString()
            .toByteArray(Charsets.UTF_8)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        cipher.updateAAD(AAD.toByteArray(Charsets.UTF_8))
        val encrypted = cipher.doFinal(plain)
        val output = cipher.iv + encrypted
        file.parentFile?.mkdirs()
        val temporary = temporaryFile
        try {
            temporary.outputStream().use { stream ->
                stream.write(output)
                stream.fd.sync()
            }
            if (!temporary.renameTo(file)) {
                throw IllegalStateException("Não foi possível substituir o arquivo do cofre.")
            }
        } finally {
            temporary.delete()
            plain.fill(0)
            output.fill(0)
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        private const val FILE_NAME = "fcc_secret_vault.bin"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "fcc_secret_vault_master_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_LENGTH = 12
        private const val TAG_BITS = 128
        private const val TAG_LENGTH_BYTES = TAG_BITS / 8
        private const val FORMAT_VERSION = 1
        private const val AAD = "free-claude-code-secret-vault-v1"
        private val NAME_PATTERN = Regex("[A-Z][A-Z0-9_]{0,63}")
    }
}
