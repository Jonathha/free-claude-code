package com.example

import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.core.view.WindowCompat
import com.example.fcc.setup.EnvironmentInstaller
import com.example.fcc.setup.SetupScreen
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

private const val ENABLE_SETUP_SCREEN = false

class MainActivity : ComponentActivity() {
    private var setupScreen: SetupScreen? = null
    private var setupBack: OnBackPressedCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!ENABLE_SETUP_SCREEN || EnvironmentInstaller.isReady(this)) {
            openApp()
        } else {
            WindowCompat.setDecorFitsSystemWindows(window, true)
            window.statusBarColor = android.graphics.Color.rgb(21, 21, 19)
            window.navigationBarColor = android.graphics.Color.rgb(21, 21, 19)
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
            setupBack = object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() { finish() }
            }.also { onBackPressedDispatcher.addCallback(this, it) }
            setupScreen = SetupScreen(this, ::openApp).also { it.show() }
        }
    }

    private fun openApp() {
        if (isFinishing || isDestroyed || (ENABLE_SETUP_SCREEN && !EnvironmentInstaller.isReady(this))) return
        setupBack?.remove()
        setupBack = null
        setupScreen?.dispose()
        setupScreen = null
        enableEdgeToEdge()
        setContent { FccAppRoot() }
    }

    override fun onDestroy() {
        setupScreen?.dispose()
        setupScreen = null
        super.onDestroy()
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
