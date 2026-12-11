package com.example.fcc.update

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

internal class ReleaseTransport(private val origin: HttpUrl) {
    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.MINUTES)
        .build()

    fun manifest(versionCode: Int): ByteArray {
        val url = origin.newBuilder()
            .encodedPath("/api/v1/update")
            .addQueryParameter("versionCode", versionCode.toString())
            .addQueryParameter("protocol", "3")
            .build()
        return getBounded(url, ENVELOPE_BYTES)
    }

    private fun getBounded(url: HttpUrl, maximum: Int): ByteArray {
        require(url.isCleanHttps() && url.host == origin.host)
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        return client.newCall(request).execute().use { response ->
            check(response.isSuccessful)
            val body = requireNotNull(response.body)
            require(body.contentLength() <= maximum)
            body.byteStream().use { it.readBounded(maximum) }
        }
    }

    fun download(apk: ReleaseApk, to: File, checkActive: () -> Unit = {}, onPercent: (Int) -> Unit) {
        require(apk.url.isCleanHttps() &&
            (apk.url.host == origin.host && apk.url.encodedPath.matches(Regex("/api/v1/apk/${apk.versionCode}/[0-9a-f]{64}")) ||
                apk.url.host == "github.com"))
        var url = apk.url
        repeat(4) { hop ->
            checkActive()
            val request = Request.Builder().url(url).header("Accept-Encoding", "identity").build()
            client.newCall(request).execute().use { response ->
                if (response.code in setOf(301, 302, 303, 307, 308)) {
                    val next = requireNotNull(response.header("Location")?.let(url::resolve))
                    require(url.host == "github.com" && hop < 3 && next.isApprovedApkRedirect())
                    url = next
                } else {
                    check(response.code == 200)
                    val body = requireNotNull(response.body)
                    val declared = body.contentLength()
                    require(declared == -1L || declared == apk.size)
                    val digest = MessageDigest.getInstance("SHA-256")
                    var received = 0L
                    var percent = 0
                    body.byteStream().use { stream ->
                        to.outputStream().buffered().use { out ->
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
                    require(received == apk.size && secureEquals(digest.digest().hex(), apk.sha256))
                    return
                }
            }
        }
        error("redirect")
    }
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
