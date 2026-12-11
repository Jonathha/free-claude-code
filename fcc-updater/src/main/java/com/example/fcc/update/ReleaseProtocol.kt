package com.example.fcc.update

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.X509EncodedKeySpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okio.ByteString.Companion.decodeBase64

internal const val ENVELOPE_BYTES = 48 * 1024
internal const val HOME_BYTES = 16 * 1024
internal const val APK_BYTES = 250_000_000L
internal const val HOME_PATH = "updates/home.json"
internal const val INTERFACE_PATH = "updates/interface.json"
internal val RESOURCE_PATHS = setOf(HOME_PATH, INTERFACE_PATH)
internal const val RESOURCE_BYTES = HOME_BYTES * 2
private val hashFormat = Regex("[0-9a-f]{64}")
private val commitFormat = Regex("[0-9a-f]{40}")
private val base64UrlFormat = Regex("[A-Za-z0-9_-]+")
private val safeSegment = Regex("[A-Za-z0-9_.-]{1,280}")

data class ReleaseApk(
    val versionCode: Int,
    val versionName: String,
    val title: String,
    val notes: String,
    val url: HttpUrl,
    val sha256: String,
    val size: Long,
    val signerSha256: String? = null,
)

data class ReleaseFile(val path: String, val url: String, val sha256: String, val size: Int, val revision: Int, val commit: String? = null)
data class ReleaseContent(
    val revision: Int,
    val mode: String,
    val title: String,
    val notes: String,
    val files: List<ReleaseFile>,
    val withdrawn: Map<String, Int> = emptyMap(),
)
internal data class ReleaseManifest(val apk: ReleaseApk?, val content: ReleaseContent?, val protocol: Int)
data class ReleaseHomeNotice(val title: String, val message: String, val tone: String)
data class ReleaseInterface(val welcome: String, val spacingDp: Int)
internal data class ReleaseResources(val home: ReleaseHomeNotice? = null, val appearance: ReleaseInterface? = null)

internal class ReleaseVerifier(key: String) {
    private val pin = runCatching {
        val bytes = requireNotNull(key.decodeBase64()).toByteArray()
        val publicKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(bytes)) as ECPublicKey
        require(publicKey.params.curve.field.fieldSize == 256)
        publicKey
    }.getOrNull()

    val enabled: Boolean get() = pin != null

    fun read(
        envelope: ByteArray, installedVersion: Int,
        now: Long = System.currentTimeMillis() / 1000, requireFresh: Boolean = true,
    ): ReleaseManifest? = runCatching {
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
        val body = bytes.jsonObject()
        val protocol = body.integer("schema", 1, 2).toInt()
        require(body.positiveInt("forVersionCode") == installedVersion)
        val issued = body.integer("issuedAt", 1, Long.MAX_VALUE - 360)
        val expires = body.integer("expiresAt", issued + 1, issued + 360)
        if (requireFresh) require(issued <= now + 60 && expires >= now)
        val apk = body.optionalObject("apk")?.let {
            val next = it.positiveInt("versionCode")
            val url = requireNotNull(it.string("url", 350).toHttpUrlOrNull())
            require(url.isApprovedApkUrl())
            ReleaseApk(
                next, it.string("versionName", 50), it.string("title", 100),
                it.string("notes", 2_000, allowBlank = true), url, it.digest("sha256"),
                it.integer("size", 1, APK_BYTES),
                if (it.containsKey("signerSha256")) it.digest("signerSha256") else null,
            )
        }?.takeIf { it.versionCode > installedVersion }
        val content = body.optionalObject("content")?.let {
            val revision = it.positiveInt("revision")
            val mode = it.string("mode", 12).also { m -> require(m == "silent" || m == "notice") }
            val files = it["files"] as? JsonArray ?: error("files")
            require(if (protocol == 1) files.size == 1 else files.size <= RESOURCE_PATHS.size)
            val parsed = files.map { element ->
                val file = element as? JsonObject ?: error("file")
                val path = file.string("path", 64)
                require(path in RESOURCE_PATHS && (protocol == 2 || path == HOME_PATH))
                val source = if (protocol == 2) file.positiveInt("revision") else revision
                require(source <= revision)
                val commit = if (protocol == 2) file.string("commit", 40).also { require(commitFormat.matches(it)) } else null
                val url = file.string("url", 200)
                val expected = if (commit != null)
                    "https://raw.githubusercontent.com/Jonathha/free-claude-code/$commit/$path"
                else "/api/v1/files/$source/${path.substringAfterLast('/')}"
                require(url == expected)
                ReleaseFile(path, url, file.digest("sha256"), file.integer("size", 1, HOME_BYTES.toLong()).toInt(), source, commit)
            }.sortedBy { file -> file.path }
            require(parsed.map { file -> file.path }.distinct().size == parsed.size)
            val withdrawn = if (protocol == 2) {
                val entries = it["withdrawn"] as? JsonArray ?: error("withdrawn")
                require(entries.size + parsed.size <= RESOURCE_PATHS.size)
                val retired = entries.map { entry ->
                    val item = entry as? JsonObject ?: error("withdrawn")
                    val path = item.string("path", 64)
                    val source = item.positiveInt("revision")
                    require(path in RESOURCE_PATHS && source <= revision)
                    path to source
                }
                require(retired.map { pair -> pair.first }.distinct().size == retired.size)
                require(retired.none { pair -> parsed.any { file -> file.path == pair.first } })
                require((parsed.map { file -> file.revision } + retired.map { pair -> pair.second }).maxOrNull() == revision)
                retired.toMap()
            } else emptyMap()
            ReleaseContent(revision, mode, it.string("title", 100), it.string("notes", 2_000, allowBlank = true), parsed, withdrawn)
        }
        ReleaseManifest(apk, content, protocol)
    }.getOrNull()
}

internal fun ReleaseContent.verifyHome(bytes: ByteArray): ReleaseHomeNotice? {
    val file = files.firstOrNull { it.path == HOME_PATH } ?: return null
    if (!file.matches(bytes)) return null
    return runCatching {
        val obj = bytes.jsonObject()
        require(obj.keys.all { it in setOf("schema", "title", "message", "tone") })
        require(obj.integer("schema", 1, 1) == 1L)
        val title = obj.string("title", 80)
        require(title.none { it == '\r' || it == '\n' })
        ReleaseHomeNotice(
            title,
            obj.string("message", 600),
            (if (obj.containsKey("tone")) obj.string("tone", 10) else "neutral")
                .also { require(it in setOf("neutral", "info", "success")) },
        )
    }.getOrNull()
}

private fun ReleaseFile.matches(bytes: ByteArray): Boolean =
    bytes.size == size && secureEquals(sha256(bytes), sha256)

internal fun ReleaseContent.verifyResources(bytes: Map<String, ByteArray>): ReleaseResources? = runCatching {
    require(bytes.keys == files.map { it.path }.toSet())
    var home: ReleaseHomeNotice? = null
    var appearance: ReleaseInterface? = null
    for (file in files) {
        val data = requireNotNull(bytes[file.path])
        require(file.matches(data))
        when (file.path) {
            HOME_PATH -> home = requireNotNull(verifyHome(data))
            INTERFACE_PATH -> {
                val obj = data.jsonObject()
                require(obj.keys == setOf("schema", "welcome", "spacingDp"))
                require(obj.integer("schema", 1, 1) == 1L)
                val welcome = obj.string("welcome", 80)
                require(welcome.none { it == '\r' || it == '\n' })
                appearance = ReleaseInterface(welcome, obj.integer("spacingDp", 12, 24).toInt())
            }
            else -> error("resource")
        }
    }
    ReleaseResources(home, appearance)
}.getOrNull()

internal fun releaseEndpoint(value: String): HttpUrl? =
    value.toHttpUrlOrNull()?.takeIf { it.isCleanHttps() && it.encodedPath == "/" && it.query == null }

internal fun HttpUrl.isApprovedApkUrl(): Boolean =
    isCleanHttps() && host == "github.com" && query == null && pathSegments.let {
        it.size == 6 && it.take(4) == listOf("Jonathha", "fcc-releases", "releases", "download") &&
            it.drop(4).all(safeSegment::matches) && it.last().endsWith(".apk")
    }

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
private fun JsonObject.optionalObject(key: String): JsonObject? =
    when (val value: JsonElement? = this[key]) {
        JsonNull -> null
        is JsonObject -> value
        else -> error(key)
    }
