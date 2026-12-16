package com.example.fcc.integrity

import android.os.Build
import android.os.SystemClock
import android.content.pm.PackageManager
import android.content.pm.PackageInfo
import java.io.IOException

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
import java.security.cert.X509Certificate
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

enum class Authorization { UNKNOWN, ACTIVE, RETIRED, SUSPENDED, BLOCKED, UNVERIFIED, OFFLINE, UNAVAILABLE, INVALID_SIGNER }

internal fun presenceHandshake(recheckKey: () -> Unit, send: (attest: Boolean) -> Int): Int {
    val status = send(false)
    if (status != 428) return status
    // A long-lived process may still have the APK identity after the chain expires.
    recheckKey()
    return send(true)
}

internal fun needsPresenceKey(bindingMatches: Boolean, expiresAt: Long?, now: Long): Boolean =
    !bindingMatches || expiresAt == null || expiresAt <= now

data class ProblemReportPayload(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val androidSdk: Int,
    val appVersion: String,
    val message: String,
    val errorLogs: String,
    val screenLogs: String,
    val requestId: String,
)

sealed interface ProblemReportResult {
    data class Accepted(val reportId: String, val duplicate: Boolean = false) : ProblemReportResult

    data class DailyLimitReached(val message: String? = null) : ProblemReportResult

    data class Rejected(val code: String?, val message: String? = null) : ProblemReportResult

    data object Unavailable : ProblemReportResult
}

internal fun canonicalReportPayloadHash(payload: ProblemReportPayload): String {
    val parts = listOf(
        payload.manufacturer,
        payload.model,
        payload.androidVersion,
        payload.androidSdk.toString(),
        payload.appVersion,
        payload.message,
        payload.errorLogs,
        payload.screenLogs,
    )
    val canonical = parts.joinToString("\n") { part ->
        "${part.toByteArray(Charsets.UTF_8).size}:$part"
    }
    return sha256(canonical.toByteArray(Charsets.UTF_8))
}

object ReleasePresence {
    const val OFFICIAL_SIGNER = "2bdf3cb5b885ba1ea7f8c03b72f621c90db0802aab76519d33d2ab06389a18c9"
    @Volatile var state = Authorization.UNKNOWN
        private set
    @Volatile var ob: String? = null
        private set
    @Volatile private var writer: LogWriter? = null
    private var acceptsLogs = false
    private val logForeground = ForegroundClock(SystemClock::elapsedRealtime)

    @Synchronized fun initializeLogs(context: Context, release: Boolean, grantConsent: Boolean = false): Boolean {
        if (writer != null) return true
        val outbox = LogOutbox(File(context.noBackupFilesDir, "fcc-events-v1"), logForeground::elapsed)
        if (grantConsent && !outbox.grantConsent()) return false
        if (!outbox.sharingAllowed) return false
        if (release) writer = LogWriter(outbox)
        return true
    }

    fun event(level: String, source: String, context: String) {
        writer?.offer(level, source, context)
    }

    fun clearPendingLogs() = writer?.clear() ?: true

    fun canSign() = registered != null && authorized()

    private fun authorized() = state == Authorization.ACTIVE || state == Authorization.RETIRED

    @Suppress("DEPRECATION")
    private fun trusted(context: Context, version: Int): Boolean {
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val pkg = context.packageManager.getPackageInfo(context.packageName, flags)
        val certs = if (Build.VERSION.SDK_INT >= 28) pkg.signingInfo?.apkContentsSigners else pkg.signatures
        ob = pkg.versionName
        return pkg.versionCode == version && certs?.singleOrNull()?.let { sha256(it.toByteArray()) } == OFFICIAL_SIGNER
    }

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
    private var lastStamp = 0L

    @Synchronized
    private fun nextStamp(): Long {
        val next = maxOf(System.currentTimeMillis(), lastStamp + 1)
        lastStamp = next
        return next
    }

    @Synchronized
    fun start(context: Context, base: String, version: Int, verified: () -> Unit) {
        if (task != null) return
        logForeground.start()
        task = executor.scheduleWithFixedDelay({
            if (state == Authorization.OFFLINE || System.currentTimeMillis() >= retryAfter) {
                runCatching {
                    if (identity == null && !trusted(context, version)) {
                        state = Authorization.INVALID_SIGNER
                        registered = null
                        retryAfter = System.currentTimeMillis() + 3600000
                        return@runCatching
                    }
                    val current = identity ?: identify(context, base, version).also { identity = it }
                    val shipment = if (registered == current && authorized() && acceptsLogs) {
                        runCatching { writer?.outbox?.due(System.currentTimeMillis()) }.getOrNull()
                    } else null
                    val status = presenceHandshake(recheckKey = { ensurePresenceKey(context, current) }) { attest ->
                        send(current, attest, if (attest) null else shipment)
                    }
                    if (status == 200 && registered != current) {
                        registered = current
                        verified()
                    }
                    if (status != 200) {
                        state = when (status) {
                            423 -> Authorization.SUSPENDED
                            451 -> Authorization.BLOCKED
                            403, 428 -> Authorization.UNVERIFIED
                            else -> Authorization.UNAVAILABLE
                        }
                        registered = null
                        retryAfter = System.currentTimeMillis() + if (status == 451) 900000 else 180000
                    }
                }.onFailure {
                    if (it is java.security.UnrecoverableKeyException) identity = null
                    registered = null
                    state = if (it is IOException) Authorization.OFFLINE else Authorization.UNAVAILABLE
                    retryAfter = System.currentTimeMillis() + 180_000 }
            }
        }, 0, 60, TimeUnit.SECONDS)
    }

    @Synchronized
    fun stop() {
        if (task == null) return
        logForeground.stop()
        task?.cancel(false)
        task = null
        // Serialize the exit behind any pending registration and before the next start.
        executor.execute {
            runCatching { writer?.outbox?.checkpointForeground() }
            registered?.let { current -> runCatching { send(current, false, online = false) } }
        }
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
        ensurePresenceKey(context, current)
        return current
    }

    private fun ensurePresenceKey(context: Context, current: Identity) {
        val prefs = context.getSharedPreferences("fcc.presence", Context.MODE_PRIVATE)
        val chain = keyStore().getCertificateChain(alias)
        val expiresAt = chain?.minOfOrNull { (it as X509Certificate).notAfter.time }
        val matches = prefs.getString("binding", null) == current.binding
        if (needsPresenceKey(matches, expiresAt, System.currentTimeMillis())) {
            val challenge = MessageDigest.getInstance("SHA-256").digest("fcc-device-v1:${current.binding}".toByteArray())
            val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore")
            generator.initialize(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
                .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256)
                .setAttestationChallenge(challenge).build())
            generator.generateKeyPair()
            prefs.edit().putString("binding", current.binding).apply()
        }
    }

    private fun keyStore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun sign(text: String): String {
        val signer = Signature.getInstance("SHA256withECDSA")
        val key = keyStore().getKey(alias, null) as? PrivateKey
            ?: throw java.security.UnrecoverableKeyException("Presence key unavailable")
        signer.initSign(key)
        signer.update(text.toByteArray())
        return encode(signer.sign())
    }

    private fun send(current: Identity, attest: Boolean, shipment: Shipment? = null, online: Boolean = true): Int {
        val time = nextStamp()
        val events = JSONArray()
        shipment?.entries?.forEach { (uid, e) ->
            events.put(JSONObject().put("uid", uid).put("level", e.level).put("source", e.source)
                .put("context", e.context).put("at", e.at))
        }
        val report = JSONObject().put("model", Build.MODEL.take(64)).put("android", Build.VERSION.SDK_INT)
            .put("online", online).put("events", events).toString()
        val json = JSONObject().put("report", report).put("id", current.id).put("time", time)
            .put("code", current.code).put("hash", current.hash)
            .put("signature", sign("fcc-presence-v2:${current.binding}:$time:${sha256(report.toByteArray())}"))
        if (attest) {
            val certs = JSONArray()
            keyStore().getCertificateChain(alias).forEach { certs.put(encode(it.encoded)) }
            json.put("chain", certs)
        }
        val url = current.origin.newBuilder().encodedPath("/api/v1/presence").build()
        val request = Request.Builder().url(url)
            .post(json.toString().toRequestBody("application/json".toMediaType())).build()
        return client.newCall(request).execute().use { response ->
            if (online && response.code == 200) {
                val result = JSONObject(response.peekBody(1024).string())
                check(result.getBoolean("ok"))
                state = when (result.getString("state")) {
                    "active" -> Authorization.ACTIVE
                    "retired" -> Authorization.RETIRED
                    else -> return@use 403
                }
                acceptsLogs = result.optInt("logProtocol") == 1
                if (shipment != null && acceptsLogs) runCatching {
                    writer?.outbox?.acknowledge(shipment, result.optString("ack"))
                }
            }
            response.code
        }
    }

    fun authorize(builder: Request.Builder, origin: HttpUrl) {
        val current = registered ?: return
        if (!authorized() || origin != current.origin) return
        runCatching {
            val time = System.currentTimeMillis()
            val signature = sign("fcc-update-v1:${current.binding}:$time")
            builder.header("X-FCC-Version", current.code.toString())
                .header("X-FCC-ID", current.id).header("X-FCC-Time", time.toString())
                .header("X-FCC-Signature", signature)
        }
    }

    fun sendProblemReport(
        context: Context,
        base: String,
        version: Int,
        payload: ProblemReportPayload,
    ): ProblemReportResult = runCatching {
        if (!trusted(context, version)) {
            return@runCatching ProblemReportResult.Rejected("UNTRUSTED_APK", null)
        }
        val current = synchronized(this) { identity ?: identify(context, base, version).also { identity = it } }
        val normalizedId = payload.requestId.lowercase()
        val payloadHash = canonicalReportPayloadHash(payload)
        var outcome: ProblemReportResult = ProblemReportResult.Unavailable

        fun submitOnce(attest: Boolean): Int {
            val time = nextStamp()
            val signature = sign("fcc-report-v1:${current.binding}:$time:$normalizedId:$payloadHash")
            val json = JSONObject()
                .put("requestId", normalizedId)
                .put("id", current.id)
                .put("time", time)
                .put("code", current.code)
                .put("hash", current.hash)
                .put("signature", signature)
                .put("manufacturer", payload.manufacturer)
                .put("model", payload.model)
                .put("androidVersion", payload.androidVersion)
                .put("androidSdk", payload.androidSdk)
                .put("appVersion", payload.appVersion)
                .put("message", payload.message)
                .put("errorLogs", payload.errorLogs)
                .put("screenLogs", payload.screenLogs)
            if (attest) {
                val certs = JSONArray()
                keyStore().getCertificateChain(alias).forEach { certs.put(encode(it.encoded)) }
                json.put("chain", certs)
            }
            val url = current.origin.newBuilder().encodedPath("/api/v1/reports").build()
            val request = Request.Builder().url(url)
                .post(json.toString().toRequestBody("application/json".toMediaType()))
                .build()
            return client.newCall(request).execute().use { response ->
                val raw = runCatching { response.peekBody(4096).string() }.getOrNull().orEmpty()
                val body = runCatching { if (raw.isNotBlank()) JSONObject(raw) else null }.getOrNull()
                val status = response.code
                outcome = when {
                    status == 200 || status == 201 -> {
                        val ok = body?.optBoolean("ok", false) == true && body.optBoolean("accepted", false)
                        val reportId = body?.optString("reportId", "").orEmpty()
                        if (ok && reportId.isNotBlank()) {
                            ProblemReportResult.Accepted(reportId, duplicate = body?.optBoolean("duplicate", false) == true)
                        } else {
                            ProblemReportResult.Unavailable
                        }
                    }
                    status == 429 && body?.optString("code") == "DAILY_LIMIT_REACHED" -> {
                        ProblemReportResult.DailyLimitReached(body.optString("error").takeIf { it.isNotBlank() })
                    }
                    status in listOf(400, 403, 423, 451) -> {
                        ProblemReportResult.Rejected(
                            body?.optString("code")?.takeIf { it.isNotBlank() },
                            body?.optString("error")?.takeIf { it.isNotBlank() },
                        )
                    }
                    else -> ProblemReportResult.Unavailable
                }
                status
            }
        }

        val status = presenceHandshake(recheckKey = { ensurePresenceKey(context, current) }) { attest ->
            submitOnce(attest)
        }
        if (status == 428) ProblemReportResult.Unavailable else outcome
    }.getOrElse {
        if (it is java.security.UnrecoverableKeyException) {
            synchronized(this) { identity = null }
        }
        ProblemReportResult.Unavailable
    }
}

private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).hex()

private fun ByteArray.hex(): String = joinToString("") { b ->
    val n = b.toInt() and 255
    "${"0123456789abcdef"[n ushr 4]}${"0123456789abcdef"[n and 15]}"
}

@Suppress("DEPRECATION")
private fun packageFlags(): Int =
    if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES

@Suppress("DEPRECATION")
private fun PackageInfo.releaseSigners(): Set<String> {
    val values = if (Build.VERSION.SDK_INT >= 28) signingInfo?.apkContentsSigners else signatures
    return values?.map { sha256(it.toByteArray()) }?.toSet().orEmpty()
}

@Suppress("DEPRECATION")
fun installedSigners(context: Context): Set<String> =
    context.packageManager.getPackageInfo(context.packageName, packageFlags()).releaseSigners()

@Suppress("DEPRECATION")
fun verifyApkIdentity(context: Context, versionCode: Int, versionName: String, signerSha256: String?, file: File): Boolean {
    val manager = context.packageManager
    val flags = packageFlags()
    val installed = manager.getPackageInfo(context.packageName, flags)
    val candidate = manager.getPackageArchiveInfo(file.absolutePath, flags) ?: return false
    fun PackageInfo.code(): Long = if (Build.VERSION.SDK_INT >= 28) longVersionCode else versionCode.toLong()
    val existingSigners = installed.releaseSigners()
    fun PackageInfo.identity() = ApkIdentity(packageName, code(), versionName, releaseSigners())
    return candidate.identity().matchesUpdate(installed.identity(), versionCode, versionName, signerSha256)
}

internal data class ApkIdentity(val pkg: String, val code: Long, val name: String?, val signers: Set<String>) {
    fun matchesUpdate(installed: ApkIdentity, offeredCode: Int, offeredName: String, signer: String?): Boolean =
        pkg == installed.pkg && code == offeredCode.toLong() && code > installed.code && name == offeredName &&
            officialUpdateSigner(signer, installed.signers) && signers == installed.signers
}

fun officialUpdateSigner(signer: String?, installed: Set<String>) =
    signer == ReleasePresence.OFFICIAL_SIGNER && installed == setOf(signer)
