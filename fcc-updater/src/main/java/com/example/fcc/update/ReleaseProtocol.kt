package com.example.fcc.update

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.X509EncodedKeySpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okio.ByteString.Companion.decodeBase64

internal const val ENVELOPE_BYTES = 48 * 1024
internal const val APK_BYTES = 250_000_000L
private val hashFormat = Regex("[0-9a-f]{64}")
private val base64UrlFormat = Regex("[A-Za-z0-9_-]+")
private val githubAssetPath = Regex("/Jonathha/fcc-releases/releases/download/[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+\\.apk")

data class ReleaseApk(
    val versionCode: Int,
    val versionName: String,
    val title: String,
    val notes: String,
    val url: HttpUrl,
    val sha256: String,
    val size: Long,
    val signerSha256: String? = null,
    val directDownload: Boolean = false,
)

internal data class ReleaseManifest(val apk: ReleaseApk?)

internal class ReleaseVerifier(key: String, private val siteOrigin: HttpUrl? = null) {
    private val pin = runCatching {
        val bytes = requireNotNull(key.decodeBase64()).toByteArray()
        val publicKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(bytes)) as ECPublicKey
        require(publicKey.params.curve.field.fieldSize == 256)
        publicKey
    }.getOrNull()

    val enabled: Boolean get() = pin != null

    fun verifiedPayload(envelope: ByteArray): ByteArray {
        require(envelope.size in 1..ENVELOPE_BYTES)
        val key = requireNotNull(pin)
        val wrapper = envelope.jsonObject()
        require(wrapper.keys == setOf("payload", "signature"))
        val bytes = wrapper.string("payload", ENVELOPE_BYTES).decodeStrictBase64Url()
        val raw = wrapper.string("signature", 86).decodeStrictBase64Url()
        require(raw.size == 64)
        val signature = Signature.getInstance("SHA256withECDSA")
        signature.initVerify(key)
        signature.update(bytes)
        require(signature.verify(raw.toDerEcdsa()))
        return bytes
    }

    fun read(
        envelope: ByteArray,
        installedVersion: Int,
        now: Long = System.currentTimeMillis() / 1000,
        requireFresh: Boolean = true,
    ): ReleaseManifest? = runCatching {
        val bytes = verifiedPayload(envelope)
        val body = bytes.jsonObject()
        // Accept the retired field only when absent/null so pre-migration manifests remain safe.
        require(body.keys.all { it in setOf("schema", "forVersionCode", "issuedAt", "expiresAt", "apk", "content") })
        val protocol = body.integer("schema", 1, 4)
        require(body.positiveInt("forVersionCode") == installedVersion)
        val issued = body.integer("issuedAt", 1, Long.MAX_VALUE - 360)
        val expires = body.integer("expiresAt", issued + 1, issued + 360)
        if (requireFresh) require(issued <= now + 60 && expires >= now)
        require(body.optionalNull("content"))
        val apk = body.optionalObject("apk")?.let {
            val next = it.positiveInt("versionCode")
            val url = requireNotNull(it.string("url", if (protocol == 4L) 2048 else 500).toHttpUrlOrNull())
            val direct = protocol == 4L && url.host != siteOrigin?.host
            require(if (direct) url.isPublicApkSource() else url.isCleanHttps() && url.isApprovedApkUrl(siteOrigin, next))
            val signer = if (it.containsKey("signerSha256")) it.digest("signerSha256") else null
            require(!direct || signer != null)
            ReleaseApk(
                next,
                it.string("versionName", 50),
                it.string("title", 100),
                it.string("notes", 2_000, allowBlank = true),
                url,
                it.digest("sha256"),
                it.integer("size", 1, APK_BYTES),
                signer,
                direct,
            )
        }?.takeIf { it.versionCode > installedVersion }
        ReleaseManifest(apk)
    }.getOrNull()
}

internal fun releaseEndpoint(value: String): HttpUrl? =
    value.toHttpUrlOrNull()?.takeIf { it.isCleanHttps() && it.encodedPath == "/" && it.query == null }

internal fun HttpUrl.isApprovedApkUrl(origin: HttpUrl?, version: Int): Boolean {
    if (origin != null && host == origin.host && port == origin.port && encodedPath.matches(Regex("/api/v1/apk/$version/[0-9a-f]{64}")) && query == null) {
        return true
    }
    return host == "github.com" && query == null && githubAssetPath.matches(encodedPath)
}

private val publicDownloadHost = Regex("(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z][a-z0-9-]{0,62}")
private val privateDownloadSuffixes = setOf("localhost", "local", "internal", "lan", "home", "test", "invalid", "example", "onion")

internal fun HttpUrl.isPublicApkSource(): Boolean =
    isCleanHttps() && publicDownloadHost.matches(host) &&
        host.substringAfterLast('.') !in privateDownloadSuffixes && !host.endsWith(".home.arpa")

internal fun HttpUrl.isApprovedApkRedirect(): Boolean =
    isCleanHttps() && host in setOf("release-assets.githubusercontent.com", "objects.githubusercontent.com")

internal fun HttpUrl.isCleanHttps(): Boolean =
    isHttps && port == 443 && username.isEmpty() && password.isEmpty() && fragment == null

internal fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).hex()

internal fun ByteArray.hex(): String = joinToString("") { b ->
    val n = b.toInt() and 255
    "${"0123456789abcdef"[n ushr 4]}${"0123456789abcdef"[n and 15]}"
}

internal fun secureEquals(a: String, b: String): Boolean =
    MessageDigest.isEqual(a.toByteArray(Charsets.US_ASCII), b.toByteArray(Charsets.US_ASCII))

internal fun String.decodeStrictBase64Url(): ByteArray {
    require(base64UrlFormat.matches(this))
    return requireNotNull(decodeBase64()).toByteArray()
}

internal fun ByteArray.toDerEcdsa(): ByteArray {
    require(size == 64)
    fun integer(offset: Int): ByteArray {
        var start = offset
        val end = offset + 32
        while (start < end - 1 && this[start] == 0.toByte()) start++
        val pad = if (this[start].toInt() < 0) 1 else 0
        val length = end - start + pad
        return ByteArray(2 + length).also { result ->
            result[0] = 2
            result[1] = length.toByte()
            copyInto(result, 2 + pad, start, end)
        }
    }
    val r = integer(0)
    val s = integer(32)
    return byteArrayOf(0x30, (r.size + s.size).toByte()) + r + s
}

internal fun ByteArray.jsonObject(): JsonObject {
    require(size < 3 || this[0] != 0xef.toByte() || this[1] != 0xbb.toByte() || this[2] != 0xbf.toByte())
    val utf8 = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
        .decode(ByteBuffer.wrap(this)).toString()
    return Json.parseToJsonElement(utf8) as? JsonObject ?: error("object")
}

internal fun JsonObject.string(key: String, maximum: Int, allowBlank: Boolean = false): String {
    val value = this[key] as? JsonPrimitive ?: error(key)
    require(value.isString)
    return value.content.also {
        require(it.length <= maximum && (allowBlank || it.isNotBlank()))
        require(it.none { ch -> ch.code in 0..8 || ch.code in 11..12 || ch.code in 14..31 || ch.code == 127 })
    }
}

internal fun JsonObject.integer(key: String, min: Long, max: Long): Long {
    val value = this[key] as? JsonPrimitive ?: error(key)
    require(!value.isString)
    val encoded = value.content
    require(encoded.length <= 19 && encoded.all { it in '0'..'9' })
    return requireNotNull(encoded.toLongOrNull()).also { require(it in min..max) }
}

internal fun JsonObject.positiveInt(key: String): Int = integer(key, 1, Int.MAX_VALUE.toLong()).toInt()

private fun JsonObject.digest(key: String) = string(key, 64).also { require(hashFormat.matches(it)) }

private fun JsonObject.optionalObject(key: String): JsonObject? = when (val value: JsonElement? = this[key]) {
    JsonNull -> null
    is JsonObject -> value
    null -> null
    else -> error(key)
}

private fun JsonObject.optionalNull(key: String): Boolean = when (val value: JsonElement? = this[key]) {
    null, JsonNull -> true
    else -> false
}

fun verifyCloudEnvelope(key: String, envelope: ByteArray): ByteArray =
    ReleaseVerifier(key).verifiedPayload(envelope)
