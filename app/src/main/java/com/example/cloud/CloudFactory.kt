package com.example.cloud

import android.app.Activity
import android.app.AppComponentFactory
import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Process
import androidx.annotation.RequiresApi

@RequiresApi(28)
class CloudFactory : AppComponentFactory() {
    override fun instantiateActivity(cl: ClassLoader, className: String, intent: Intent?): Activity =
        super.instantiateActivity(if (className == "com.example.MainActivity") CloudRuntime.loader ?: cl else cl, className, intent)

    override fun instantiateService(cl: ClassLoader, className: String, intent: Intent?): Service =
        super.instantiateService(if (className == "com.example.fcc.service.ProxyServerService") CloudRuntime.loader ?: cl else cl, className, intent)
}

class ReopenActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pid = intent.getIntExtra("source", -1)
        if (pid > 0 && pid != Process.myPid() && savedInstanceState == null) {
            Process.killProcess(pid)
            window.decorView.postDelayed({
                packageManager.getLaunchIntentForPackage(packageName)?.let {
                    startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                }
                finish()
            }, 350)
        } else finish()
    }
}
