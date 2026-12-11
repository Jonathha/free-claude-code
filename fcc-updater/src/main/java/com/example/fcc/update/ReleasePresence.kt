package com.example.fcc.update

import android.content.Context
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

object ReleasePresence {
    private const val alias = "fcc.presence.v1"
    private val executor = Executors.newSingleThreadScheduledExecutor()
    private val client by lazy {
        OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .callTimeout(20, TimeUnit.SECONDS).build()
    }
    private data class Identity(val origin: HttpUrl, val id: String, val code: Int, val hash: String) {
        val binding get() = "$id:$code:$hash"
    }
    private var task: ScheduledFuture<*>? = null
    private var identity: Identity? = null
    @Volatile private var registered: Identity? = null
    private var retryAfter = 0L

    @Synchronized
    fun start(context: Context, base: String, version: Int) {
        if (task != null) return
        task = executor.scheduleWithFixedDelay({
            if (System.currentTimeMillis() >= retryAfter) {
                runCatching {
                    val current = identity ?: identify(context, base, version).also { identity = it }
                    var status = send(current, false)
                    if (status == 428) status = send(current, true)
                    if (status == 200 && registered != current) {
                        registered = current
                        ReleaseController.onPresenceVerified()
                    }
                    if (status == 403) {
                        registered = null
                        identity = null
                        retryAfter = System.currentTimeMillis() + 3_600_000
                    }
                }.onFailure { retryAfter = System.currentTimeMillis() + 180_000 }
            }
        }, 0, 60, TimeUnit.SECONDS)
    }

    @Synchronized
    fun stop() {
        task?.cancel(false)
        task = null
    }

    private fun identify(context: Context, base: String, version: Int): Identity {
        val origin = base.toHttpUrl()
        require(origin.isHttps)
        val device = requireNotNull(Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID))
        val id = sha256("fcc-device:${context.packageName}:$device".toByteArray())
        val digest = MessageDigest.getInstance("SHA-256")
        File(context.applicationInfo.sourceDir).inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        val current = Identity(origin, id, version, digest.digest().hex())
        val prefs = context.getSharedPreferences("fcc.presence", Context.MODE_PRIVATE)
        val store = keyStore()
        val chain = store.getCertificateChain(alias)
        if (prefs.getString("binding", null) != current.binding || chain.isNullOrEmpty() ||
            chain.any { (it as java.security.cert.X509Certificate).notAfter.time <= System.currentTimeMillis() }) {
            val challenge = MessageDigest.getInstance("SHA-256").digest("fcc-device-v1:${current.binding}".toByteArray())
            val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore")
            generator.initialize(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
                .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256)
                .setAttestationChallenge(challenge).build())
            generator.generateKeyPair()
            prefs.edit().putString("binding", current.binding).apply()
        }
        return current
    }

    private fun keyStore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun sign(text: String): String {
        val signer = Signature.getInstance("SHA256withECDSA")
        signer.initSign(keyStore().getKey(alias, null) as PrivateKey)
        signer.update(text.toByteArray())
        return encode(signer.sign())
    }

    private fun send(current: Identity, attest: Boolean): Int {
        val time = System.currentTimeMillis()
        val json = JSONObject().put("id", current.id).put("time", time)
            .put("code", current.code).put("hash", current.hash)
            .put("signature", sign("fcc-presence-v1:${current.binding}:$time"))
        if (attest) {
            val certs = JSONArray()
            keyStore().getCertificateChain(alias).forEach { certs.put(encode(it.encoded)) }
            json.put("chain", certs)
        }
        val url = current.origin.newBuilder().encodedPath("/api/v1/presence").build()
        val request = Request.Builder().url(url)
            .post(json.toString().toRequestBody("application/json".toMediaType())).build()
        return client.newCall(request).execute().use { it.code }
    }

    internal fun authorize(builder: Request.Builder, origin: HttpUrl) {
        val current = registered ?: return
        if (origin != current.origin) return
        runCatching {
            val time = System.currentTimeMillis()
            val signature = sign("fcc-update-v1:${current.binding}:$time")
            builder.header("X-FCC-Version", current.code.toString())
                .header("X-FCC-ID", current.id).header("X-FCC-Time", time.toString())
                .header("X-FCC-Signature", signature)
        }
    }
}
