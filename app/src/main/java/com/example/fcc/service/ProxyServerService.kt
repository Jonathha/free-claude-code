package com.example.fcc.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.fcc.FccRuntime

class ProxyServerService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        FccRuntime.init(applicationContext)
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val runtime = FccRuntime.get(applicationContext)
        if (action != ACTION_START && action != ACTION_RESTART && action != ACTION_STOP) {
            releaseWakeLock()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        when (action) {
            ACTION_STOP -> {
                runtime.proxyServer.stop()
                runtime.messagingManager.stop()
                releaseWakeLock()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val notification = buildNotification(runtime, starting = true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        val started = if (action == ACTION_RESTART) runtime.proxyServer.restart() else runtime.proxyServer.start()
        if (!started) {
            releaseWakeLock()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, buildNotification(runtime))
        acquireWakeLock()
        return START_REDELIVER_INTENT
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        releaseWakeLock()
        super.onDestroy()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "fcc:proxy_wakelock").apply {
            setReferenceCounted(false)
            acquire(60 * 60 * 1000L) // max 1h lease per start/restart
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.proxy_service_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.proxy_service_channel_desc)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(runtime: FccRuntime, starting: Boolean = false): Notification {
        val cfg = runtime.configStore.current()
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ProxyServerService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val restartIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, ProxyServerService::class.java).setAction(ACTION_RESTART),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (starting) "Iniciando proxy FCC" else getString(R.string.proxy_notif_title))
            .setContentText(if (starting) "Iniciando servidor local…" else "http://127.0.0.1:${(runtime.proxyServer.state.value as? com.example.fcc.proxy.ProxyServerState.Running)?.port ?: cfg.port} • ${cfg.model}")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(0, getString(R.string.proxy_notif_restart), restartIntent)
            .addAction(0, getString(R.string.proxy_notif_stop), stopIntent)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "fcc_proxy_foreground"
        const val NOTIFICATION_ID = 8082
        const val ACTION_START = "com.example.fcc.ACTION_START"
        const val ACTION_STOP = "com.example.fcc.ACTION_STOP"
        const val ACTION_RESTART = "com.example.fcc.ACTION_RESTART"

        fun startService(context: Context) {
            val intent = Intent(context, ProxyServerService::class.java).setAction(ACTION_START)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopService(context: Context) {
            val intent = Intent(context, ProxyServerService::class.java).setAction(ACTION_STOP)
            runCatching { context.startService(intent) }
        }

        fun restartService(context: Context) {
            val intent = Intent(context, ProxyServerService::class.java).setAction(ACTION_RESTART)
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
