package com.example.fcc.config

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.example.fcc.model.FccConfig
import com.example.fcc.proxy.AdminAccess
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class SecureConfigStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val configFile = File(context.filesDir, "fcc_secure_config.bin")
    private val lock = Any()

    private var unreadableConfig = false
    private val _config = MutableStateFlow(loadInternal())
    val config: StateFlow<FccConfig> = _config.asStateFlow()

    fun current(): FccConfig = _config.value

    internal fun ensureLocalProxyAuth(): FccConfig = synchronized(lock) {
        // Never replace saved credentials with defaults after a failed keystore read.
        checkWritable()
        val current = _config.value
        val next = AdminAccess.forLocalExecution(current)
        if (next === current) current else replace(next)
    }

    fun update(transform: (FccConfig) -> FccConfig): FccConfig {
        synchronized(lock) {
            checkWritable()
            val next = transform(_config.value)
            saveInternal(next)
            _config.value = next
            return next
        }
    }

    fun replace(next: FccConfig): FccConfig {
        synchronized(lock) {
            saveInternal(next)
            _config.value = next
            return next
        }
    }

    private fun loadInternal(): FccConfig {
        if (!configFile.exists()) return FccConfig()
        return runCatching {
            val bytes = configFile.readBytes()
            check(bytes.size > GCM_IV_LENGTH + 1)
            val iv = bytes.copyOfRange(0, GCM_IV_LENGTH)
            val cipherText = bytes.copyOfRange(GCM_IV_LENGTH, bytes.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(allowCreate = false), GCMParameterSpec(GCM_TAG_BITS, iv))
            val plain = cipher.doFinal(cipherText).toString(Charsets.UTF_8)
            json.decodeFromString<FccConfig>(plain)
        }.getOrElse {
            unreadableConfig = true
            FccConfig()
        }
    }

    private fun checkWritable() {
        check(!unreadableConfig) { "Não foi possível ler a configuração protegida do FCC." }
    }

    private fun saveInternal(cfg: FccConfig) {
        checkWritable()
        val plain = json.encodeToString(FccConfig.serializer(), cfg).toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plain)
        val tmp = File.createTempFile("fcc_secure_config.", ".tmp", context.filesDir)
        try {
            tmp.outputStream().use { out ->
                out.write(iv + encrypted)
                out.fd.sync()
            }
            check(tmp.renameTo(configFile)) { "Não foi possível salvar a configuração protegida do FCC." }
        } finally {
            tmp.delete()
        }
        unreadableConfig = false
    }

    private fun getOrCreateSecretKey(allowCreate: Boolean = true): SecretKey {
        // Use AndroidKeyStore on real Android devices; deterministic fallback only when AndroidKeyStore is absent (e.g. JVM Robolectric).
        val hasAndroidKeyStore = runCatching { KeyStore.getInstance(ANDROID_KEYSTORE) }.isSuccess
        if (!hasAndroidKeyStore) {
            val fallbackFile = File(context.filesDir, ".fcc_test_keystore")
            val raw = if (fallbackFile.exists() && fallbackFile.length() == 32L) {
                fallbackFile.readBytes()
            } else {
                check(allowCreate) { "Chave de configuração indisponível." }
                ByteArray(32).also {
                    SecureRandom().nextBytes(it)
                    fallbackFile.writeBytes(it)
                }
            }
            return SecretKeySpec(raw, "AES")
        }

        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        check(allowCreate) { "Chave de configuração indisponível." }

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "fcc_config_master_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH = 12
        private const val GCM_TAG_BITS = 128
    }
}
