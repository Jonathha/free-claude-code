package com.example.fcc.update

import com.example.fcc.integrity.ReleasePresence
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.InetAddress
import java.net.Proxy
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

internal class ManifestUnavailable(val retrySeconds: Long) : java.io.IOException()
internal class DownloadLimit(val seconds: Long) : java.io.IOException()

internal class ReleaseTransport(private val origin: HttpUrl,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.MINUTES)
        .build()
) {
    private val publicDownloads by lazy {
        client.newBuilder().proxy(Proxy.NO_PROXY).dns(object : Dns {
            override fun lookup(hostname: String): List<InetAddress> =
                Dns.SYSTEM.lookup(hostname).filter(InetAddress::isPublicDownloadAddress).ifEmpty {
                    throw UnknownHostException("A hospedagem não resolveu para um endereço público.")
                }
        }).build()
    }

    fun manifest(versionCode: Int): ByteArray {
        fun url(protocol: String) = origin.newBuilder()
            .encodedPath("/api/v1/update")
            .addQueryParameter("versionCode", versionCode.toString())
            .addQueryParameter("protocol", protocol)
            .build()
        return getBounded(url("4"), ENVELOPE_BYTES, allowUnsupported = true)
            ?: checkNotNull(getBounded(url("3"), ENVELOPE_BYTES))
    }

    private fun getBounded(url: HttpUrl, maximum: Int, allowUnsupported: Boolean = false): ByteArray? {
        require(url.isCleanHttps() && url.host == origin.host)
        val request = Request.Builder().url(url).header("Accept", "application/json").apply {
            ReleasePresence.authorize(this, origin)
        }.build()
        return client.newCall(request).execute().use { response ->
            if (allowUnsupported && response.code == 400) return@use null
            if (response.code == 429 || response.code >= 500) {
                throw ManifestUnavailable(response.header("Retry-After")?.toLongOrNull()?.coerceIn(1, 86400) ?: 0)
            }
            check(response.isSuccessful)
            val body = requireNotNull(response.body)
            require(body.contentLength() <= maximum)
            body.byteStream().use { it.readBounded(maximum) }
        }
    }

    fun download(apk: ReleaseApk, to: File, checkActive: () -> Unit = {}, onPercent: (Int) -> Unit) {
        require(if (apk.directDownload) apk.url.isPublicApkSource() && apk.signerSha256 != null
            else apk.url.isCleanHttps() && apk.url.isApprovedApkUrl(origin, apk.versionCode))
        val downloadClient = if (apk.directDownload) publicDownloads else client
        val ticket = File(to.path + ".ticket")
        val previous = to.length().takeIf { it in 1 until apk.size } ?: 0L
        var url = apk.url
        repeat(4) { hop ->
            checkActive()
            val request = Request.Builder().url(url).header("Accept-Encoding", "identity").apply {
                if (previous > 0) header("Range", "bytes=$previous-")
                if (url.host == origin.host && url.port == origin.port) {
                    ReleasePresence.authorize(this, origin)
                    if (previous > 0 && ticket.isFile) header("X-FCC-Transfer", ticket.readText())
                }
            }.build()
            downloadClient.newCall(request).execute().use { response ->
                if (response.code in setOf(301, 302, 303, 307, 308)) {
                    val next = requireNotNull(response.header("Location")?.let(url::resolve))
                    require(hop < 3 && if (apk.directDownload) next.isPublicApkSource()
                        else url.host == "github.com" && next.isApprovedApkRedirect())
                    url = next
                } else {
                    if (response.code == 429) throw DownloadLimit(response.header("Retry-After")?.toLongOrNull()?.coerceIn(1, 86400) ?: 60)
                    if (response.code >= 500) throw java.io.IOException("Servidor indisponível")
                    val offset = if (response.code == 206) {
                        require(previous > 0 && response.header("Content-Range") == "bytes $previous-${apk.size - 1}/${apk.size}")
                        previous
                    } else {
                        check(response.code == 200)
                        0L
                    }
                    if (url.host == origin.host && url.port == origin.port) {
                        response.header("X-FCC-Transfer")?.takeIf { it.matches(Regex("[a-f0-9-]{36}")) }?.let { ticket.writeText(it) }
                    }
                    val type = response.header("Content-Type")?.substringBefore(';')?.trim().orEmpty()
                    require(!type.startsWith("text/", ignoreCase = true) &&
                        !type.equals("application/json", ignoreCase = true) &&
                        !type.equals("application/xhtml+xml", ignoreCase = true))
                    val body = requireNotNull(response.body)
                    val declared = body.contentLength()
                    require(declared == -1L || declared == apk.size - offset)
                    val digest = MessageDigest.getInstance("SHA-256")
                    if (offset > 0) to.inputStream().use { prefix ->
                        val block = ByteArray(65536)
                        while (true) {
                            checkActive()
                            val count = prefix.read(block)
                            if (count < 0) break
                            digest.update(block, 0, count)
                        }
                    }
                    var received = offset
                    var percent = 0
                    body.byteStream().use { stream ->
                        java.io.FileOutputStream(to, offset > 0).buffered().use { out ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                checkActive()
                                val n = stream.read(buffer)
                                if (n < 0) break
                                require(n <= apk.size - received)
                                digest.update(buffer, 0, n)
                                out.write(buffer, 0, n)
                                received += n
                                val progress = (received * 100 / apk.size).toInt().coerceAtMost(99)
                                if (progress > percent) {
                                    percent = progress
                                    onPercent(progress)
                                }
                            }
                        }
                    }
                    if (received != apk.size) throw java.io.EOFException()
                    require(secureEquals(digest.digest().hex(), apk.sha256))
                    ticket.delete()
                    return
                }
            }
        }
        error("redirect")
    }
}

internal fun InetAddress.isPublicDownloadAddress(): Boolean {
    if (isAnyLocalAddress || isLoopbackAddress || isLinkLocalAddress || isSiteLocalAddress || isMulticastAddress) return false
    val bytes = address
    val first = bytes[0].toInt() and 255
    val second = bytes[1].toInt() and 255
    val third = bytes[2].toInt() and 255
    // Only globally routable unicast ranges are eligible. Avoid LAN, CGNAT,
    // special-purpose IPv4 ranges and IPv6 unique-local or mapped addresses.
    if (bytes.size == 4) return first in 1..223 &&
        !(first == 100 && second in 64..127) && !(first == 198 && second in 18..19) &&
        !(first == 192 && second == 0 && third in setOf(0, 2)) &&
        !(first == 198 && second == 51 && third == 100) && !(first == 203 && second == 0 && third == 113)
    return bytes.size == 16 && first in 0x20..0x3f &&
        !(first == 0x20 && second == 0x01 && third == 0x0d && (bytes[3].toInt() and 255) == 0xb8)
}

private fun InputStream.readBounded(maximum: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val count = read(buffer)
        if (count < 0) return out.toByteArray()
        require(count <= maximum - out.size())
        out.write(buffer, 0, count)
    }
}
