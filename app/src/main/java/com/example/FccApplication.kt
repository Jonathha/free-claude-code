package com.example

import android.app.Application
import com.example.fcc.diagnostics.DiagnosticLog

class FccApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (android.os.Build.VERSION.SDK_INT >= 28 && Application.getProcessName() == packageName && !BuildConfig.DEBUG) {
            com.example.cloud.CloudRuntime.initialize(this)
        }
        DiagnosticLog.install(this)
    }
}
