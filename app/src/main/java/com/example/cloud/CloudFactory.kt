package com.example.cloud

import android.app.Activity
import android.app.AppComponentFactory
import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.Process
import android.os.RemoteException
import androidx.annotation.RequiresApi

@RequiresApi(28)
class CloudFactory : AppComponentFactory() {
    override fun instantiateActivity(cl: ClassLoader, className: String, intent: Intent?): Activity =
        super.instantiateActivity(if (className == "com.example.MainActivity") CloudRuntime.loader ?: cl else cl, className, intent)

    override fun instantiateService(cl: ClassLoader, className: String, intent: Intent?): Service =
        super.instantiateService(if (className == "com.example.fcc.service.ProxyServerService") CloudRuntime.loader ?: cl else cl, className, intent)
}

class ReopenActivity : Activity() {
    private val sourceBinder by lazy { intent.extras?.getBinder("source") }
    private var reopened = false

    private fun launch() {
        if (reopened || isFinishing || isDestroyed) return
        reopened = true
        packageManager.getLaunchIntentForPackage(packageName)?.let {
            startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val source = sourceBinder
        if (source == null || source is android.os.Binder) {
            finish()
            return
        }
        // Wait for the original process to exit before Android resolves the launcher.
        try {
            source.linkToDeath(IBinder.DeathRecipient { runOnUiThread { launch() } }, 0)
            Messenger(source).send(Message.obtain(null, REOPEN))
        } catch (_: RemoteException) {
            launch()
        }
    }

    companion object {
        private const val REOPEN = 1

        fun request(context: android.content.Context) {
            val source = Messenger(Handler(Looper.getMainLooper()) { message ->
                if (message.what == REOPEN) Process.killProcess(Process.myPid())
                true
            })
            context.startActivity(Intent(context, ReopenActivity::class.java)
                .putExtras(Bundle().apply { putBinder("source", source.binder) })
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        }
    }
}
