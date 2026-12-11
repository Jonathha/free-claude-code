package com.example.fcc.update

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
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
    private val opened = AtomicBoolean(false)
    private val refreshLock = Mutex()

    private fun openSession() {
        if (opened.compareAndSet(false, true)) scope.launch { refresh() }
    }

    private suspend fun refresh(connection: ReleaseTransport = transport): Boolean = refreshLock.withLock {
        val job = currentCoroutineContext()
        try {
            job.ensureActive()
            val manifest = verifier.read(connection.manifest(version), version) ?: return@withLock false
            updateOffer(compatibleApk(manifest.apk), job::ensureActive)
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    private fun compatibleApk(apk: ReleaseApk?): ReleaseApk? {
        if (apk == null || apk.signerSha256 == null) return apk
        val installed = runCatching { installedSigners(app) }.getOrNull()
        return apk.takeIf { installed == setOf(apk.signerSha256) }
    }

    private fun updateOffer(apk: ReleaseApk?, checkActive: () -> Unit) {
        val before = mutable.value
        if (before.progress != null || before.installing) return
        val ready = if (apk == null) null else {
            val candidate = File(downloadFolder, "free-claude-code-${apk.versionCode}.apk")
            if (before.apk == apk && before.ready == candidate && candidate.isFile && candidate.length() == apk.size) candidate
            else candidate.takeIf {
                try {
                    verifyDownloadedFile(it, apk, checkActive) && verifyApkIdentity(app, apk, it)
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
        var failed = false
        return try {
            checkActive()
            check(confirmOffer(apk, connection))
            checkActive()
            if (!downloadFolder.isDirectory) check(downloadFolder.mkdirs())
            val partial = File(downloadFolder, "download.partial.apk")
            val result = File(downloadFolder, "free-claude-code-${apk.versionCode}.apk")
            try {
                connection.download(apk, partial, checkActive) { percent ->
                    mutable.update { it.copy(progress = percent) }
                }
                checkActive()
                check(verifyApkIdentity(app, apk, partial))
                check(confirmOffer(apk, connection))
                checkActive()
                check(partial.renameTo(result))
                downloadFolder.listFiles()?.forEach { if (it != result) it.delete() }
                ready = result
            } finally {
                partial.delete()
            }
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
            false
        } finally {
            mutable.update {
                it.copy(
                    progress = null,
                    ready = ready.takeIf { _ -> it.apk == apk },
                    failure = if (failed) "Não foi possível confirmar, baixar e validar o APK. Tente novamente." else null,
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
                if (!confirmOffer(apk)) return@launch
                if (!verifyDownloadedFile(ready, apk) || !verifyApkIdentity(app, apk, ready)) {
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

        internal fun onPresenceVerified() {
            val controller = current ?: return
            if (controller.opened.get()) controller.scope.launch { controller.refresh() }
        }

        fun from(context: Context, endpoint: String, publicKey: String, version: Int): ReleaseController? =
            configured(context, endpoint, publicKey, version)?.also { it.openSession() }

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

@Suppress("DEPRECATION")
private fun packageFlags(): Int =
    if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES

@Suppress("DEPRECATION")
private fun PackageInfo.releaseSigners(): Set<String> {
    val values = if (Build.VERSION.SDK_INT >= 28) signingInfo?.apkContentsSigners else signatures
    return values?.map { sha256(it.toByteArray()) }?.toSet().orEmpty()
}

@Suppress("DEPRECATION")
private fun installedSigners(context: Context): Set<String> =
    context.packageManager.getPackageInfo(context.packageName, packageFlags()).releaseSigners()

@Suppress("DEPRECATION")
private fun verifyApkIdentity(context: Context, offered: ReleaseApk, file: File): Boolean {
    val manager = context.packageManager
    val flags = packageFlags()
    val installed = manager.getPackageInfo(context.packageName, flags)
    val candidate = manager.getPackageArchiveInfo(file.absolutePath, flags) ?: return false
    fun PackageInfo.code(): Long = if (Build.VERSION.SDK_INT >= 28) longVersionCode else versionCode.toLong()
    val existingSigners = installed.releaseSigners()
    return candidate.packageName == installed.packageName &&
        candidate.code() == offered.versionCode.toLong() && candidate.code() > installed.code() &&
        candidate.versionName == offered.versionName &&
        existingSigners.isNotEmpty() && existingSigners == candidate.releaseSigners() &&
        (offered.signerSha256 == null || existingSigners == setOf(offered.signerSha256))
}
