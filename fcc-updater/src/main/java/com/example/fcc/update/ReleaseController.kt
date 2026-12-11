package com.example.fcc.update

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Network
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ReleaseUi(
    val home: ReleaseHomeNotice? = null,
    val appearance: ReleaseInterface? = null,
    val notice: ReleaseContent? = null,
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
        if (opened.compareAndSet(false, true)) scope.launch { refresh(activate = true) }
    }

    private suspend fun refresh(activate: Boolean, connection: ReleaseTransport = transport): Boolean = refreshLock.withLock {
        val job = currentCoroutineContext()
        val store = ReleaseStore(File(app.noBackupFilesDir, "release-content"), verifier, version)
        val active = runCatching { store.open() }.getOrNull()
        if (activate) showContent(active)
        val pending = runCatching { store.readPending() }.getOrNull()
        val revision = active?.highestRevision ?: 0
        try {
            job.ensureActive()
            val envelope = connection.manifest(version, revision)
            job.ensureActive()
            val manifest = verifier.read(envelope, version) ?: return@withLock false
            val apk = compatibleApk(manifest.apk)
            updateOffer(apk, job::ensureActive)
            val offered = manifest.content
            when (decideBundle(active, pending, manifest)) {
                ContentDecision.KEEP -> {
                    if ((active?.protocol != 2 && pending?.protocol != 2) || manifest.protocol == 2) store.discardPending()
                }
                ContentDecision.CLEAR -> {
                    val cleared = StoredRelease(offered?.revision ?: revision, envelope, emptyMap(), ReleaseResources(), offered, manifest.protocol)
                    job.ensureActive()
                    store.applyConfirmed(cleared, pending, activate)
                    if (activate) showContent(cleared)
                }
                ContentDecision.PROMOTE -> {
                    val confirmed = requireNotNull(offered)
                    val source = pending?.takeIf { it.protocol == manifest.protocol && it.content == confirmed } ?: requireNotNull(active)
                    val bytes = confirmed.files.associate { file -> file.path to requireNotNull(source.bytes[file.path]) }
                    val resources = confirmed.verifyResources(bytes) ?: return@withLock false
                    val promoted = StoredRelease(confirmed.revision, envelope, bytes, resources, confirmed, manifest.protocol)
                    job.ensureActive()
                    store.applyConfirmed(promoted, pending, activate)
                    if (activate) showContent(promoted)
                }
                ContentDecision.STAGE -> {
                    val next = requireNotNull(offered)
                    val bytes = next.files.associate { file ->
                        job.ensureActive()
                        val cached = listOfNotNull(active, pending).firstOrNull { file in it.content?.files.orEmpty() }
                        file.path to (cached?.bytes?.get(file.path) ?: connection.resource(file))
                    }
                    val resources = next.verifyResources(bytes) ?: return@withLock false
                    job.ensureActive()
                    store.stage(StoredRelease(next.revision, envelope, bytes, resources, next, manifest.protocol))
                }
            }
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            false
        }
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
                } catch (failure: Exception) {
                    false
                }
            }
        }
        checkActive()
        mutable.compareAndSet(before, before.copy(apk = apk, ready = ready,
            failure = before.failure.takeIf { before.apk == apk && ready == null }))
    }

    private fun showContent(release: StoredRelease?) {
        mutable.update { it.copy(home = release?.notice, appearance = release?.resources?.appearance,
            notice = release?.content?.takeIf { content -> content.mode == "notice" && content.files.isNotEmpty() }) }
    }

    private fun compatibleApk(apk: ReleaseApk?): ReleaseApk? {
        if (apk == null || apk.signerSha256 == null) return apk
        val installed = runCatching { installedSigners(app) }.getOrNull()
        return apk.takeIf { installed == setOf(apk.signerSha256) }
    }

    private fun confirmOffer(apk: ReleaseApk, connection: ReleaseTransport = transport): Boolean {
        val manifest = requireNotNull(verifier.read(connection.manifest(version, 0), version))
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
        if (reserveDownload(apk)) scope.launch { downloadReserved(apk, automatic = false) }
    }

    private suspend fun downloadReserved(apk: ReleaseApk, automatic: Boolean,
                                         connection: ReleaseTransport = transport,
                                         networkAllowed: () -> Boolean = { true }): Boolean {
        val job = currentCoroutineContext()
        var nextNetworkCheck = 0L
        val checkActive = {
            job.ensureActive()
            val now = SystemClock.elapsedRealtime()
            if (automatic && now >= nextNetworkCheck) {
                check(networkAllowed())
                nextNetworkCheck = now + 1_000
            }
        }
        var ready: File? = null
        var failed = false
        try {
            checkActive()
            check(confirmOffer(apk, connection))
            checkActive()
            if (!downloadFolder.isDirectory) check(downloadFolder.mkdirs())
            val partial = File(downloadFolder, "download.partial.apk")
            val result = File(downloadFolder, "free-claude-code-${apk.versionCode}.apk")
            try {
                val progress: (Int) -> Unit = { percent ->
                    mutable.update { it.copy(progress = percent) }
                }
                val installed = File(app.applicationInfo.sourceDir)
                if (!connection.downloadDelta(apk, installed, partial, checkActive, progress)) {
                    checkActive()
                    progress(0)
                    connection.download(apk, partial, checkActive = checkActive, onPercent = progress)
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
            return true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            failed = true
            return false
        } finally {
            mutable.update {
                it.copy(
                    progress = null,
                    ready = ready.takeIf { _ -> it.apk == apk },
                    failure = if (failed && !automatic) "Não foi possível confirmar, baixar e validar o APK. Tente novamente." else null,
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
                        mutable.update {
                            it.copy(failure = "Se quiser instalar, autorize neste dispositivo e toque em Instalar novamente.")
                        }
                    } else {
                        val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", ready)
                        context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "application/vnd.android.package-archive")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        })
                    }
                }
            } catch (failure: Exception) {
                mutable.update { it.copy(failure = "Não foi possível confirmar a atualização ou abrir o instalador. Tente novamente.") }
            } finally {
                mutable.update { it.copy(installing = false) }
            }
        }
    }

    companion object {
        @Volatile private var current: ReleaseController? = null

        fun from(context: Context, endpoint: String, publicKey: String, version: Int): ReleaseController? =
            configured(context, endpoint, publicKey, version)?.also { it.openSession() }

        suspend fun backgroundCheck(context: Context, endpoint: String, publicKey: String, version: Int,
                                    network: Network, prefetchApk: Boolean,
                                    networkAllowed: () -> Boolean): Boolean = withContext(Dispatchers.IO) {
            val controller = configured(context, endpoint, publicKey, version) ?: return@withContext true
            val connection = controller.transport.onNetwork(network)
            if (!controller.refresh(activate = false, connection = connection)) return@withContext false
            val apk = controller.state.value.apk
            if (prefetchApk && networkAllowed() && apk != null && apk.signerSha256 != null && controller.reserveDownload(apk)) {
                controller.downloadReserved(apk, automatic = true, connection = connection, networkAllowed = networkAllowed)
            } else true
        }

        private fun configured(context: Context, endpoint: String, publicKey: String, version: Int): ReleaseController? {
            if (endpoint.isBlank() || publicKey.isBlank() || version <= 0) return null
            current?.let { return it }
            return synchronized(this) {
                current ?: run {
                    val origin = releaseEndpoint(endpoint) ?: return null
                    val verifier = ReleaseVerifier(publicKey)
                    if (!verifier.enabled) return null
                    ReleaseController(context, ReleaseTransport(origin), verifier, version).also { current = it }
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
