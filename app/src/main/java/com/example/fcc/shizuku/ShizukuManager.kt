package com.example.fcc.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.example.BuildConfig
import com.example.fcc.proxy.ProxyLogBuffer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import rikka.shizuku.Shizuku

sealed interface ShizukuStatus {
    val label: String

    data object NotInstalled : ShizukuStatus {
        override val label = "Shizuku não instalado"
    }

    data object NotRunning : ShizukuStatus {
        override val label = "Shizuku inativo (precisa ADB)"
    }

    data class PermissionRequired(val apiVersion: Int) : ShizukuStatus {
        override val label = "Permissão necessária"
    }

    data class Ready(val uid: Int, val apiVersion: Int) : ShizukuStatus {
        override val label: String
            get() = if (uid == 0) "Ativo (root uid 0)" else "Ativo (shell uid $uid)"
    }
}

class ShizukuManager(
    private val context: Context,
    private val logBuffer: ProxyLogBuffer,
) {
    private val _status = MutableStateFlow<ShizukuStatus>(ShizukuStatus.NotRunning)
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    private val bindMutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var shellService: IShizukuShellService? = null

    @Volatile
    private var pendingBind: CompletableDeferred<IShizukuShellService?>? = null

    private val userServiceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(context.packageName, ShizukuShellUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("shizuku_shell")
            .tag("fcc_shizuku_shell")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val stub = service?.let { IShizukuShellService.Stub.asInterface(it) }
            shellService = stub
            pendingBind?.complete(stub)
            logBuffer.info("Shizuku", "Bound ShizukuShellUserService")
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            shellService = null
            logBuffer.warn("Shizuku", "ShizukuShellUserService disconnected")
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        shellService = null
        refreshStatus()
    }

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == SHIZUKU_PERMISSION_REQUEST_CODE) {
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                logBuffer.info("Shizuku", "Shizuku permission granted")
            } else {
                logBuffer.warn("Shizuku", "Shizuku permission denied")
            }
            refreshStatus()
        }
    }

    fun register() {
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionListener)
        }
        refreshStatus()
    }

    fun unregister() {
        runCatching {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionListener)
            if (shellService != null) {
                Shizuku.unbindUserService(userServiceArgs, serviceConnection, true)
            }
        }
        shellService = null
    }

    fun refreshStatus(): ShizukuStatus {
        val installed = isShizukuAppInstalled()
        if (!installed && !pingBinderSafe()) {
            _status.value = ShizukuStatus.NotInstalled
            return _status.value
        }
        if (!pingBinderSafe()) {
            _status.value = ShizukuStatus.NotRunning
            return _status.value
        }
        val version = runCatching { Shizuku.getVersion() }.getOrDefault(-1)
        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        if (!granted) {
            _status.value = ShizukuStatus.PermissionRequired(version)
            return _status.value
        }
        val uid = runCatching { Shizuku.getUid() }.getOrDefault(2000)
        _status.value = ShizukuStatus.Ready(uid = uid, apiVersion = version)
        return _status.value
    }

    fun requestPermission(): Boolean {
        val current = refreshStatus()
        if (current is ShizukuStatus.Ready) return true
        if (!pingBinderSafe()) return false
        return runCatching {
            Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
            true
        }.getOrElse {
            logBuffer.warn("Shizuku", "Failed to request permission: ${it.message}")
            false
        }
    }

    fun openShizukuApp(): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    suspend fun executeShell(
        command: String,
        cwd: String? = null,
        timeoutMs: Long = 15_000L,
    ): ShizukuExecPayload = withContext(Dispatchers.IO) {
        val service = ensureBoundService()
            ?: return@withContext ShizukuExecPayload(
                exitCode = 126,
                stdout = "",
                stderr = "Shizuku shell service is unavailable. Ensure Shizuku is running and permission is granted.",
                uid = -1,
            )
        return@withContext runCatching {
            val raw = service.exec(command, cwd ?: "", timeoutMs)
            json.decodeFromString(ShizukuExecPayload.serializer(), raw)
        }.getOrElse { err ->
            shellService = null
            ShizukuExecPayload(
                exitCode = 1,
                stdout = "",
                stderr = "Shizuku exec error: ${err.message ?: err.javaClass.simpleName}",
                uid = -1,
            )
        }
    }

    suspend fun ensureForegroundServiceViaShizuku(serviceClassName: String): Boolean {
        if (refreshStatus() !is ShizukuStatus.Ready) return false
        val pkg = context.packageName
        val cmd = "am start-foreground-service -n $pkg/$serviceClassName"
        val res = executeShell(cmd, timeoutMs = 5_000L)
        if (res.exitCode == 0) {
            logBuffer.info("Shizuku", "Foreground service ensured via uid ${res.uid}")
            return true
        }
        return false
    }

    suspend fun stopForegroundServiceViaShizuku(serviceClassName: String): Boolean {
        if (refreshStatus() !is ShizukuStatus.Ready) return false
        val pkg = context.packageName
        val res = executeShell("am stopservice -n $pkg/$serviceClassName", timeoutMs = 5_000L)
        return res.exitCode == 0
    }

    private suspend fun ensureBoundService(): IShizukuShellService? {
        shellService?.takeIf { runCatching { it.asBinder().pingBinder() }.getOrDefault(false) }?.let {
            return it
        }
        if (refreshStatus() !is ShizukuStatus.Ready) return null
        return bindMutex.withLock {
            shellService?.takeIf { runCatching { it.asBinder().pingBinder() }.getOrDefault(false) }?.let {
                return@withLock it
            }
            val deferred = CompletableDeferred<IShizukuShellService?>()
            pendingBind = deferred
            withContext(Dispatchers.Main) {
                runCatching {
                    Shizuku.bindUserService(userServiceArgs, serviceConnection)
                }.onFailure {
                    deferred.complete(null)
                }
            }
            withTimeoutOrNull(4_000L) { deferred.await() }
        }
    }

    private fun isShizukuAppInstalled(): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        }.getOrDefault(false)
    }

    private fun pingBinderSafe(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val SHIZUKU_PERMISSION_REQUEST_CODE = 2000
        const val ADB_ACTIVATION_COMMAND =
            "adb shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh"
    }
}
