package com.example.cloud

import com.example.BuildConfig
import com.example.fcc.integrity.ReleasePresence
import java.io.File
import java.io.FileOutputStream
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
        val partial = File(root, "${part.hash}.part")
        if (partial.length() > part.size) check(partial.delete())
        val offset = partial.length()
        if (offset < part.size) {
            val request = request("", part, revision).newBuilder().apply {
                if (offset > 0) header("Range", "bytes=$offset-")
            }.build()
            client.newCall(request).execute().use { response ->
                if (response.code == 404 || response.code == 410) throw RevisionGone()
                if (response.code == 416) partial.delete()
                val append = response.code == 206
                check(append || response.code == 200)
                if (append) {
                    check(response.header("Content-Range") == "bytes $offset-${part.size - 1}/${part.size}")
                }
                var total = if (append) offset else 0L
                val body = requireNotNull(response.body)
                check(body.contentLength() == part.size - total)
                FileOutputStream(partial, append).use { out ->
                    val stream = body.byteStream()
                    val buffer = ByteArray(65536)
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
        }
        job.ensureActive()
        if (partial.digest() != part.hash) {
            partial.delete()
            error("Módulo Nuvem inválido")
        }
        check(partial.setReadOnly() && partial.renameTo(part.file(root)))
    }

    private class RevisionGone : java.io.IOException()

    private fun removeCloud(): Long? {
        check(CloudRuntime.prefs.edit().clear().putBoolean("removed", true).commit())
        if (CloudRuntime.active != null) return 0L
        CloudRuntime.root.deleteRecursively()
        return null
    }

    suspend fun refresh(hash: String, progress: (String?) -> Unit): Long? = lock.withLock {
        val prefs = CloudRuntime.prefs
        val root = CloudRuntime.root
        val offer = fetch(hash)
        if (offer.removed) return@withLock removeCloud()
        val rev = offer.revision
        val highest = prefs.getLong("highest", 0)
        if (rev == 0L || rev == CloudRuntime.active?.revision ||
            rev < highest || rev == prefs.getLong("failed", 0)) return@withLock null
        check(root.isDirectory || root.mkdirs())
        // A first download can stop before there is a pending revision to activate.
        if (prefs.getString("hash", null) != hash) {
            val source = File(CloudRuntime.app.applicationInfo.sourceDir)
            check(prefs.edit().clear().putString("source", source.path).putLong("stamp", source.lastModified())
                .putString("hash", hash).commit())
        }
        if (rev > highest && prefs.contains("pending")) {
            check(prefs.edit().remove("pending").remove("trying").commit())
        }
        val keep = (CloudRuntime.active?.parts.orEmpty() + offer.parts).map { it.file(root) }.toMutableSet()
        keep.addAll(offer.parts.map { File(root, "${it.hash}.part") })
        keep.add(File(root, "native-" + offer.parts.last().hash))
        CloudRuntime.nativeDir?.let { keep.add(it) }
        root.listFiles()?.filterNot { it in keep }?.forEach { it.deleteRecursively() }
        try {
            for ((index, part) in offer.parts.withIndex()) {
                if (part.valid(root)) continue
                progress("Atualizando Nuvem · ${index + 1} de ${offer.parts.size}")
                download(part, rev, root)
            }
            currentCoroutineContext().ensureActive()
            offer.prepare(root)
            val latest = fetch(hash)
            if (latest.removed) return@withLock removeCloud()
            currentCoroutineContext().ensureActive()
            check(latest.revision == rev && latest.parts == offer.parts && ReleasePresence.authorizedHash() == hash)
            check(prefs.edit().putLong("highest", rev)
                .putString("pending", String(latest.bytes, Charsets.UTF_8)).commit())
            rev
        } catch (e: RevisionGone) {
            if (fetch(hash).removed) removeCloud() else throw e
        } finally { progress(null) }
    }
}
