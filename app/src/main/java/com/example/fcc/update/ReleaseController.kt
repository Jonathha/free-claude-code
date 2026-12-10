package com.example.fcc.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class ReleaseUi(
    val home: ReleaseHomeNotice? = null,
    val notice: ReleaseContent? = null,
    val apk: ReleaseApk? = null,
    val progress: Int? = null,
    val ready: File? = null,
    val failure: String? = null,
)

internal class ReleaseController private constructor(
    context: Context,
    private val transport: ReleaseTransport,
    private val verifier: ReleaseVerifier,
) {
    private val app = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutable = MutableStateFlow(ReleaseUi())
    val state = mutable.asStateFlow()
    private val downloadFolder = File(app.cacheDir, "verified-releases")

    init { scope.launch { openAndCheck() } }

    private fun openAndCheck() {
        val version = BuildConfig.VERSION_CODE
        val store = ReleaseStore(File(app.noBackupFilesDir, "release-content"), verifier, version)
        val active = runCatching { store.open() }.getOrNull()
        mutable.update { state ->
            state.copy(
                home = active?.notice,
                notice = active?.content?.takeIf { it.mode == "notice" },
            )
        }
        val revision = active?.highestRevision ?: 0
        runCatching {
            val envelope = transport.manifest(version, revision)
            val manifest = verifier.read(envelope, version) ?: return
            mutable.update { it.copy(apk = manifest.apk) }
            val offered = manifest.content
            val next = nextContentRevision(revision, active?.content != null, offered?.revision) ?: return
            if (offered == null) {
                store.stage(StoredRelease(next, envelope, null, null, null))
            } else {
                val bytes = transport.home(offered.file)
                val notice = offered.verifyHome(bytes) ?: return
                store.stage(StoredRelease(next, envelope, bytes, notice, offered))
            }
        }
    }

    fun startDownload(apk: ReleaseApk) {
        val current = mutable.value
        if (current.apk != apk || current.progress != null || current.ready != null) return
        if (!mutable.compareAndSet(current, current.copy(progress = 0, failure = null))) return
        scope.launch {
            val downloaded = runCatching {
                if (!downloadFolder.isDirectory) check(downloadFolder.mkdirs())
                // Only the verified filename is ever exposed through the provider.
                val partial = File(downloadFolder, "download.partial.apk")
                val result = File(downloadFolder, "free-claude-code-${apk.versionCode}.apk")
                try {
                    transport.download(apk, partial) { percent -> mutable.update { it.copy(progress = percent) } }
                    check(verifyApkIdentity(app, apk, partial))
                    check(partial.renameTo(result))
                    downloadFolder.listFiles()?.forEach { if (it != result) it.delete() }
                    result
                } finally {
                    partial.delete()
                }
            }
            mutable.update {
                it.copy(
                    progress = null,
                    ready = downloaded.getOrNull(),
                    failure = if (downloaded.isFailure) "Não foi possível baixar e validar o APK. Tente novamente." else null,
                )
            }
        }
    }

    fun openInstaller(context: Context) {
        val current = mutable.value
        val apk = current.apk ?: return
        val ready = current.ready ?: return
        if (!ready.isFile || ready.length() != apk.size) {
            mutable.update { it.copy(ready = null, failure = "O download não está mais disponível. Baixe novamente.") }
            return
        }
        runCatching {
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
                mutable.update { it.copy(failure = null) }
            }
        }.onFailure {
            mutable.update { state ->
                state.copy(failure = "Não foi possível abrir o instalador do Android.")
            }
        }
    }

    companion object {
        @Volatile private var current: ReleaseController? = null

        fun from(context: Context): ReleaseController? {
            if (BuildConfig.FCC_UPDATE_BASE_URL.isBlank() || BuildConfig.FCC_UPDATE_PUBLIC_KEY.isBlank()) return null
            current?.let { return it }
            return synchronized(this) {
                current ?: run {
                    val origin = releaseEndpoint(BuildConfig.FCC_UPDATE_BASE_URL) ?: return null
                    val verifier = ReleaseVerifier(BuildConfig.FCC_UPDATE_PUBLIC_KEY)
                    if (!verifier.enabled) return null
                    ReleaseController(context, ReleaseTransport(origin), verifier).also { current = it }
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
private fun verifyApkIdentity(context: Context, offered: ReleaseApk, file: File): Boolean {
    val manager = context.packageManager
    val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
    val installed = manager.getPackageInfo(context.packageName, flags)
    val candidate = manager.getPackageArchiveInfo(file.absolutePath, flags) ?: return false
    fun PackageInfo.code(): Long = if (Build.VERSION.SDK_INT >= 28) longVersionCode else versionCode.toLong()
    fun PackageInfo.signers(): Set<String> {
        val values = if (Build.VERSION.SDK_INT >= 28) signingInfo?.apkContentsSigners else signatures
        return values?.map { sha256(it.toByteArray()) }?.toSet().orEmpty()
    }
    val existingSigners = installed.signers()
    return candidate.packageName == installed.packageName &&
        candidate.code() == offered.versionCode.toLong() && candidate.code() > installed.code() &&
        candidate.versionName == offered.versionName &&
        existingSigners.isNotEmpty() && existingSigners == candidate.signers()
}
