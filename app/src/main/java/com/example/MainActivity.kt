package com.example

import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import com.example.fcc.diagnostics.DiagnosticLog
import com.example.fcc.integrity.ReleasePresence
import com.example.fcc.update.ReleaseController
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
    private var lastSlowTouchLogAt: Long? = null

    override fun onStart() {
        super.onStart()
        if (!BuildConfig.DEBUG && BuildConfig.FCC_UPDATE_BASE_URL.isNotBlank()) {
            ReleasePresence.start(applicationContext, BuildConfig.FCC_UPDATE_BASE_URL, BuildConfig.VERSION_CODE) { ReleaseController.onPresenceVerified() }
        }
    }

    override fun onStop() {
        if (!isChangingConfigurations) ReleasePresence.stop()
        super.onStop()
    }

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

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val start = SystemClock.uptimeMillis()
        val action = event.actionMasked
        val deliveryDelay = (start - event.eventTime).coerceAtLeast(0L)
        val handled = super.dispatchTouchEvent(event)
        val duration = SystemClock.uptimeMillis() - start
        if (deliveryDelay >= 250L || duration >= 100L) {
            val now = SystemClock.uptimeMillis()
            val last = lastSlowTouchLogAt
            if (last == null || now - last >= 2000L) {
                lastSlowTouchLogAt = now
                DiagnosticLog.record("WARN", "UI", "Toque anormal | ação: " +
                    MotionEvent.actionToString(action) + " | atraso: " + deliveryDelay +
                    " ms | processamento: " + duration + " ms | tratado: " + handled +
                    " | foco: " + hasWindowFocus())
            }
        }
        return handled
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
