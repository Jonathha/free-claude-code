package com.example

import android.app.Application
import com.example.fcc.diagnostics.DiagnosticLog

class FccApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        DiagnosticLog.install(this)
    }
}
