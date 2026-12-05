package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FccAppRoot()
        }
    }

    override fun onResume() {
        super.onResume()
        com.example.fcc.diagnostics.DiagnosticWatchdog.foreground(true)
    }

    override fun onPause() {
        com.example.fcc.diagnostics.DiagnosticWatchdog.foreground(false)
        super.onPause()
    }
}
