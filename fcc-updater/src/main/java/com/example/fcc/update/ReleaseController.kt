package com.example.fcc.update

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.example.fcc.integrity.installedSigners
import com.example.fcc.integrity.officialUpdateSigner
import com.example.fcc.integrity.verifyApkIdentity
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import java.security.MessageDigest
import android.os.SystemClock
import com.example.fcc.integrity.ReleasePresence
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import android.provider.Settings

data class ReleaseUi(
    val apk: ReleaseApk? = null,
    val progress: Int? = null,
    val ready: File? = null,
    val failure: String? = null,
    val installing: Boolean = false,
    val checkFailure: String? = null,
    val retryAllowed: Boolean = true,
)

class ReleaseController private constructor(
    context: Context,
    private val transport: ReleaseTransport,
    private val verifier: ReleaseVerifier,
    private val version: Int,
) {
    private val app = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutable = MutableStateFlow(ReleaseUi())
    val state = mutable.asStateFlow()
    private val downloadFolder = File(app.cacheDir, "verified-releases")
    private val wakeup = Channel<Boolean>(Channel.CONFLATED)
    private val schedule = UpdateSchedule()
    private val refreshLock = Mutex()

    fun retryCheck() {
        wakeup.trySend(true)
    }

    // One foreground observer. Resuming the Activity does not reset the retry deadline.
    suspend fun watch() = withContext(Dispatchers.IO) {
        var foreground = true
        var manual = false
        while (true) {
            currentCoroutineContext().ensureActive()
            val wait = refreshLock.withLock {
                val signed = ReleasePresence.canSign()
                val now = SystemClock.elapsedRealtime()
                if (schedule.due(now, signed, manual, foreground)) {
                    val ui = mutable.value
                    if (ui.progress != null || ui.installing) return@withLock 60_000L
                    refresh(signed)
                }
                schedule.remaining(SystemClock.elapsedRealtime())
            }
            foreground = false
            manual = withTimeoutOrNull(wait) { wakeup.receive() } ?: false
        }
    }

    private suspend fun refresh(signed: Boolean) {
        val job = currentCoroutineContext()
        try {
            job.ensureActive()
            val manifest = requireNotNull(verifier.read(transport.manifest(version), version))
            job.ensureActive()
            updateOffer(compatibleApk(manifest.apk), job::ensureActive)
            mutable.update { it.copy(checkFailure = null, retryAllowed = true) }
            schedule.success(SystemClock.elapsedRealtime(), signed)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            job.ensureActive()
            val retry = (error as? ManifestUnavailable)?.retrySeconds ?: 0
            schedule.failure(SystemClock.elapsedRealtime(), signed, retry)
            val message = when {
                retry > 0 -> "Consulta de atualização indisponível. Aguarde ${(retry + 59) / 60} min."
                error is ManifestUnavailable -> "Servidor de atualizações indisponível."
                error is java.io.IOException -> "Sem conexão para consultar atualizações."
                else -> "Não foi possível validar a atualização."
            }
            ReleasePresence.event("WARN", "Update", if (error is java.io.IOException) "connection" else "invalid")
            mutable.update { it.copy(checkFailure = message, retryAllowed = retry == 0L) }
        }
    }

    private fun compatibleApk(apk: ReleaseApk?): ReleaseApk? {
        if (apk == null) return null
        val installed = runCatching { installedSigners(app) }.getOrNull() ?: return null
        return apk.takeIf { officialUpdateSigner(apk.signerSha256, installed) }
    }

    private fun updateOffer(apk: ReleaseApk?, checkActive: () -> Unit) {
        val before = mutable.value
        if (before.progress != null || before.installing) return
        val ready = if (apk == null) null else {
            val candidate = File(downloadFolder, "free-claude-code-${apk.versionCode}.apk")
            if (before.apk == apk && before.ready == candidate && candidate.isFile && candidate.length() == apk.size) candidate
            else candidate.takeIf {
                try {
                    verifyDownloadedFile(it, apk, checkActive) && verifyApkIdentity(app, apk.versionCode, apk.versionName, apk.signerSha256, it)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    false
                }
            }
        }
        checkActive()
        mutable.compareAndSet(before, before.copy(apk = apk, ready = ready,
            failure = before.failure.takeIf { before.apk == apk && ready == null }))
    }

    private fun confirmOffer(apk: ReleaseApk, connection: ReleaseTransport = transport): Boolean {
        val manifest = requireNotNull(verifier.read(connection.manifest(version), version))
        val latest = compatibleApk(manifest.apk)
        if (latest == apk) return true
        mutable.update { it.copy(apk = latest, ready = null) }
        return false
    }

    private fun reserveDownload(apk: ReleaseApk): Boolean {
        val current = mutable.value
        if (current.apk != apk || current.progress != null || current.ready != null || current.installing) return false
        return mutable.compareAndSet(current, current.copy(progress = 0, failure = null))
    }

    fun startDownload(apk: ReleaseApk) {
        if (reserveDownload(apk)) scope.launch { downloadReserved(apk) }
    }

    private suspend fun downloadReserved(apk: ReleaseApk, connection: ReleaseTransport = transport): Boolean {
        val job = currentCoroutineContext()
        val checkActive = { job.ensureActive() }
        var ready: File? = null
        var failureMessage: String? = null
        return try {
            checkActive()
            check(confirmOffer(apk, connection))
            checkActive()
            if (!downloadFolder.isDirectory) check(downloadFolder.mkdirs())
            val partial = File(downloadFolder, "download-${apk.sha256}.partial.apk")
            val result = File(downloadFolder, "free-claude-code-${apk.versionCode}.apk")
            try {
                if (!verifyDownloadedFile(partial, apk, checkActive)) connection.download(apk, partial, checkActive) { percent ->
                    mutable.update { it.copy(progress = percent) }
                }
                checkActive()
                check(verifyApkIdentity(app, apk.versionCode, apk.versionName, apk.signerSha256, partial))
                check(confirmOffer(apk, connection))
                checkActive()
                check(partial.renameTo(result))
                downloadFolder.listFiles()?.forEach { if (it != result) it.delete() }
                ready = result
                ReleasePresence.event("INFO", "Update", "verified")
            } catch (failure: Exception) {
                if (failure !is java.io.IOException && failure !is CancellationException) partial.delete()
                throw failure
            }
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val reason = when (error) {
                is DownloadLimit -> "limited"
                is java.io.IOException -> "connection"
                else -> "invalid"
            }
            ReleasePresence.event("ERROR", "Update", reason)
            failureMessage = when (error) {
                is ManifestUnavailable -> "O servidor de atualizações está indisponível. Tente mais tarde."
                is DownloadLimit -> "Limite de downloads. Tente novamente em ${error.seconds / 60} min ${error.seconds % 60} s."
                is java.io.IOException -> "Conexão interrompida. Toque para tentar retomar o download."
                else -> "Não foi possível confirmar ou validar o APK. Verifique a atualização."
            }
            false
        } finally {
            mutable.update {
                it.copy(
                    progress = null,
                    ready = ready.takeIf { _ -> it.apk == apk },
                    failure = failureMessage,
                )
            }
        }
    }

    fun openInstaller(context: Context) {
        val current = mutable.value
        val apk = current.apk ?: return
        val ready = current.ready ?: return
        if (current.installing || !mutable.compareAndSet(current, current.copy(installing = true, failure = null))) return
        scope.launch {
            try {
                if (!verifyDownloadedFile(ready, apk) || !verifyApkIdentity(app, apk.versionCode, apk.versionName, apk.signerSha256, ready)) {
                    ready.delete()
                    mutable.update { it.copy(ready = null, failure = "O APK não passou na verificação. Baixe novamente.") }
                    return@launch
                }
                if (!confirmOffer(apk)) return@launch
                withContext(Dispatchers.Main.immediate) {
                    val activity = context as? Activity
                    if (activity?.isFinishing == true || activity?.isDestroyed == true) return@withContext
                    if (Build.VERSION.SDK_INT >= 26 && !app.packageManager.canRequestPackageInstalls()) {
                        context.startActivity(Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:${app.packageName}"),
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        mutable.update { it.copy(failure = "Se quiser instalar, autorize neste dispositivo e toque em Instalar novamente.") }
                    } else {
                        val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", ready)
                        context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "application/vnd.android.package-archive")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        })
                    }
                }
            } catch (_: Exception) {
                mutable.update { it.copy(failure = "Não foi possível confirmar a atualização ou abrir o instalador. Tente novamente.") }
            } finally {
                mutable.update { it.copy(installing = false) }
            }
        }
    }

    companion object {
        @Volatile private var current: ReleaseController? = null

        fun onPresenceVerified() {
            val controller = current ?: return
            controller.wakeup.trySend(false)
        }

        fun from(context: Context, endpoint: String, publicKey: String, version: Int): ReleaseController? =
            configured(context, endpoint, publicKey, version)

        private fun configured(context: Context, endpoint: String, publicKey: String, version: Int): ReleaseController? {
            if (endpoint.isBlank() || publicKey.isBlank() || version <= 0) return null
            current?.let { return it }
            return synchronized(this) {
                current ?: run {
                    val origin = releaseEndpoint(endpoint) ?: return null
                    val verifier = ReleaseVerifier(publicKey, origin)
                    if (!verifier.enabled) return null
                    val app = context.applicationContext
                    // Remove cached data from the retired dynamic-content updater. This directory
                    // belonged only to that updater; conversations and user settings live elsewhere.
                    File(app.noBackupFilesDir, "release-content").deleteRecursively()
                    ReleaseController(app, ReleaseTransport(origin), verifier, version).also { current = it }
                }
            }
        }
    }
}

private fun verifyDownloadedFile(file: File, offered: ReleaseApk, checkActive: () -> Unit = {}): Boolean {
    if (!file.isFile || file.length() != offered.size) return false
    val digest = MessageDigest.getInstance("SHA-256")
    var count = 0L
    file.inputStream().buffered().use { stream ->
        val bytes = ByteArray(64 * 1024)
        while (true) {
            checkActive()
            val read = stream.read(bytes)
            if (read < 0) break
            if (read > offered.size - count) return false
            digest.update(bytes, 0, read)
            count += read
        }
    }
    return count == offered.size && secureEquals(digest.digest().hex(), offered.sha256)
}
