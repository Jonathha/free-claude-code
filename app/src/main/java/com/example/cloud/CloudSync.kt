package com.example.cloud

import com.example.BuildConfig
import com.example.fcc.integrity.ReleasePresence
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

internal object CloudSync {
    private val lock = Mutex()
    private val client by lazy {
        OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .callTimeout(5, TimeUnit.MINUTES).build()
    }

    private fun request(nonce: String, part: CloudPart? = null, revision: Long = 0): Request {
        val origin = BuildConfig.FCC_UPDATE_BASE_URL.toHttpUrl()
        require(origin.isHttps && origin.encodedPath == "/" && origin.query == null)
        val url = origin.newBuilder().encodedPath("/api/v1/cloud")
            .addQueryParameter("code", BuildConfig.VERSION_CODE.toString())
            .addQueryParameter("nonce", nonce)
        if (part != null) url.addQueryParameter("module", part.name).addQueryParameter("rev", revision.toString())
        return Request.Builder().url(url.build()).header("Accept-Encoding", "identity")
            .apply { ReleasePresence.authorize(this, origin) }.build()
    }

    private fun fetch(hash: String): CloudOffer {
        val nonce = UUID.randomUUID().toString().replace("-", "")
        return client.newCall(request(nonce)).execute().use { response ->
            check(response.isSuccessful)
            CloudOffer(response.peekBody(49153L).bytes(), hash, nonce)
        }
    }

    private suspend fun download(part: CloudPart, revision: Long, root: File) {
        val job = currentCoroutineContext()
        val tmp = File.createTempFile("module", ".tmp", root)
        try {
            client.newCall(request("", part, revision)).execute().use { response ->
                check(response.isSuccessful)
                val body = requireNotNull(response.body)
                check(body.contentLength() == part.size)
                tmp.outputStream().use { out ->
                    check(tmp.setReadOnly())
                    val stream = body.byteStream()
                    val buffer = ByteArray(65536)
                    var total = 0L
                    while (true) {
                        job.ensureActive()
                        val read = stream.read(buffer)
                        if (read < 0) break
                        total += read
                        check(total <= part.size)
                        out.write(buffer, 0, read)
                    }
                    check(total == part.size)
                    out.fd.sync()
                }
            }
            check(tmp.digest() == part.hash && tmp.renameTo(part.file(root)))
        } finally { tmp.delete() }
    }

    suspend fun refresh(hash: String, progress: (String?) -> Unit): Long? = lock.withLock {
        val prefs = CloudRuntime.prefs
        val root = CloudRuntime.root
        val offer = fetch(hash)
        if (offer.removed) {
            check(prefs.edit().clear().putBoolean("removed", true).commit())
            if (CloudRuntime.active == null) root.deleteRecursively()
            return@withLock if (CloudRuntime.active != null) 0L else null
        }
        val rev = offer.revision
        if (rev == 0L || rev == CloudRuntime.active?.revision ||
            rev < prefs.getLong("highest", 0) || rev == prefs.getLong("failed", 0)) return@withLock null
        check(root.isDirectory || root.mkdirs())
        try {
            for ((index, part) in offer.parts.withIndex()) {
                if (part.valid(root)) continue
                progress("Atualizando Nuvem · ${index + 1} de ${offer.parts.size}")
                download(part, rev, root)
            }
            currentCoroutineContext().ensureActive()
            offer.prepare(root)
            val latest = fetch(hash)
            check(latest.revision == rev && latest.parts == offer.parts && ReleasePresence.authorizedHash() == hash)
            val source = File(CloudRuntime.app.applicationInfo.sourceDir)
            check(prefs.edit().putString("source", source.path).putLong("stamp", source.lastModified())
                .putString("hash", hash).putLong("highest", rev).remove("removed")
                .putString("pending", String(latest.bytes, Charsets.UTF_8)).commit())
            rev
        } finally { progress(null) }
    }
}
