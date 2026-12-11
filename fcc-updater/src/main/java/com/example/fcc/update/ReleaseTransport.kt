package com.example.fcc.update

import android.net.Network
import java.io.File
import java.io.RandomAccessFile
import java.io.OutputStream
import java.security.DigestOutputStream
import java.util.concurrent.CancellationException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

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

    // The block map is only a transfer hint. The signed manifest's complete APK
    // digest and the existing package/certificate checks remain authoritative.
    fun downloadDelta(apk: ReleaseApk, installed: File, to: File,
                      checkActive: () -> Unit, onPercent: (Int) -> Unit): Boolean {
        var complete = false
        try {
            checkActive()
            require(apk.url.isApprovedApkUrl() && installed.isFile && installed.length() in 1..APK_BYTES)
            val mapUrl = apk.url.newBuilder()
                .setPathSegment(apk.url.pathSegments.lastIndex, apk.url.pathSegments.last() + ".blocks").build()
            val map = releaseResponse(mapUrl, null, checkActive) { response ->
                require(response.code == 200)
                val body = requireNotNull(response.body)
                require(body.contentLength() <= ReleaseDelta.MAP_BYTES)
                body.byteStream().use { it.readBounded(ReleaseDelta.MAP_BYTES) }
            }
            val blocks = ReleaseDelta.parse(map, apk.size, apk.sha256)
            val local = ReleaseDelta.scan(installed, checkActive)
            val offsets = blocks.map { local[ReleaseBlockKey(it.size, it.hash)] }
            val reused = blocks.indices.sumOf { if (offsets[it] != null) blocks[it].size.toLong() else 0L }
            val ranges = offsets.indices.count { offsets[it] == null && (it == 0 || offsets[it - 1] != null) }
            if (reused < apk.size / 4 || ranges > 48) return false
            val digest = MessageDigest.getInstance("SHA-256")
            var written = 0L
            val buffer = ByteArray(64 * 1024)
            RandomAccessFile(installed, "r").use { source ->
                DigestOutputStream(to.outputStream().buffered(), digest).use { output ->
                    fun progress(count: Long) {
                        written += count
                        onPercent((written * 100 / apk.size).toInt().coerceAtMost(99))
                    }
                    var index = 0
                    while (index < blocks.size) {
                        checkActive()
                        val offset = offsets[index]
                        if (offset != null) {
                            source.seek(offset)
                            var remaining = blocks[index].size
                            while (remaining > 0) {
                                checkActive()
                                val n = minOf(remaining, buffer.size)
                                source.readFully(buffer, 0, n)
                                output.write(buffer, 0, n)
                                remaining -= n
                            }
                            progress(blocks[index].size.toLong())
                            index++
                        } else {
                            val start = blocks[index].offset
                            var end = start
                            while (index < blocks.size && offsets[index] == null) {
                                end += blocks[index].size
                                index++
                            }
                            fetchRange(apk, start, end, output, buffer, checkActive) { progress(it) }
                        }
                    }
                }
            }
            complete = written == apk.size && to.length() == apk.size &&
                secureEquals(digest.digest().hex(), apk.sha256)
            return complete
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            checkActive()
            return false
        } finally {
            if (!complete) to.delete()
        }
    }

    private fun fetchRange(apk: ReleaseApk, start: Long, end: Long, output: OutputStream,
                           buffer: ByteArray, checkActive: () -> Unit, progress: (Long) -> Unit) {
        require(start >= 0 && end > start && end <= apk.size)
        releaseResponse(apk.url, "bytes=$start-${end - 1}", checkActive) { response ->
            require(response.code == 206 &&
                response.header("Content-Range") == "bytes $start-${end - 1}/${apk.size}")
            val body = requireNotNull(response.body)
            val length = end - start
            require(body.contentLength() == -1L || body.contentLength() == length)
            body.byteStream().use { stream ->
                var remaining = length
                while (remaining > 0) {
                    checkActive()
                    val n = stream.read(buffer, 0, minOf(remaining, buffer.size.toLong()).toInt())
                    require(n > 0)
                    output.write(buffer, 0, n)
                    remaining -= n
                    progress(n.toLong())
                }
                require(stream.read() == -1)
            }
        }
    }

    private fun <T> releaseResponse(initial: HttpUrl, range: String?, checkActive: () -> Unit,
                                    consume: (Response) -> T): T {
        require(initial.isCleanHttps() && initial.host == "github.com" && initial.query == null)
        var url = initial
        repeat(4) { hop ->
            checkActive()
            val request = Request.Builder().url(url).header("Accept-Encoding", "identity").apply {
                if (range != null) header("Range", range)
            }.build()
            forDownloads.newCall(request).execute().use { response ->
                if (response.code in setOf(301, 302, 303, 307, 308)) {
                    val next = requireNotNull(response.header("Location")?.let(url::resolve))
                    require(hop < 3 && next.isApprovedApkRedirect())
                    url = next
                } else {
                    require(response.header("Content-Encoding")?.equals("identity", ignoreCase = true) != false)
                    return consume(response)
                }
            }
        }
        error("redirect")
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
