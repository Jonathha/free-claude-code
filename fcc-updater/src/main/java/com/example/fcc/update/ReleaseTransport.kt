package com.example.fcc.update

import android.net.Network
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

internal class ReleaseTransport(private val origin: HttpUrl, network: Network? = null) {
    private val client = OkHttpClient.Builder()
        .followRedirects(false).followSslRedirects(false)
        .connectTimeout(8, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(22, TimeUnit.SECONDS)
        .apply {
            if (network != null) {
                socketFactory(network.socketFactory)
                dns(object : okhttp3.Dns {
                    override fun lookup(hostname: String): List<java.net.InetAddress> =
                        network.getAllByName(hostname).toList()
                })
            }
        }
        .build()
    private val forDownloads = client.newBuilder().callTimeout(8, TimeUnit.MINUTES).build()

    fun onNetwork(network: Network): ReleaseTransport = ReleaseTransport(origin, network)

    fun manifest(versionCode: Int, revision: Int): ByteArray {
        val url = origin.newBuilder()
            .encodedPath("/api/v1/update")
            .addQueryParameter("versionCode", versionCode.toString())
            .addQueryParameter("revision", revision.toString())
            .addQueryParameter("protocol", "2")
            .build()
        return getBounded(url, ENVELOPE_BYTES)
    }

    fun resource(file: ReleaseFile): ByteArray {
        require(file.path in RESOURCE_PATHS && file.size in 1..HOME_BYTES)
        val url = if (file.commit == null) requireNotNull(origin.resolve(file.url))
            else requireNotNull(file.url.toHttpUrlOrNull()).also {
                require(it.toString() == file.url && it.host == "raw.githubusercontent.com" &&
                    it.isCleanHttps() && it.encodedPath ==
                    "/Jonathha/free-claude-code/${file.commit}/${file.path}")
            }
        return getBounded(url, file.size)
    }

    private fun getBounded(url: HttpUrl, maximum: Int): ByteArray {
        require(url.isCleanHttps() && url.host in setOf(origin.host, "raw.githubusercontent.com"))
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        return client.newCall(request).execute().use { response ->
            check(response.isSuccessful)
            val body = requireNotNull(response.body)
            require(body.contentLength() <= maximum)
            body.byteStream().use { it.readBounded(maximum) }
        }
    }

    fun download(apk: ReleaseApk, to: File, checkActive: () -> Unit = {}, onPercent: (Int) -> Unit) {
        var url = apk.url
        require(url.isApprovedApkUrl())
        repeat(4) { hop ->
            checkActive()
            val request = Request.Builder().url(url).header("Accept-Encoding", "identity").build()
            forDownloads.newCall(request).execute().use { response ->
                if (response.code in setOf(301, 302, 303, 307, 308)) {
                    val next = requireNotNull(response.header("Location")?.let(url::resolve))
                    require(hop < 3 && next.isApprovedApkRedirect())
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
