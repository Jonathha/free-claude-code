package com.example.fcc.setup

import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.example.fcc.diagnostics.DiagnosticLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class SetupScreen(private val activity: ComponentActivity, private val onReady: () -> Unit) {
    private var web: WebView? = null
    private var job: Job? = null
    private var loaded = false
    private var disposed = false
    private var state = SetupState()

    fun show() {
        if (disposed) return
        try {
            web = createSetupWebView(activity, onLoaded = {
                loaded = true
                render()
                completeIfReady()
            }, onRetry = {
                if (state.error.isNotEmpty()) start()
            }, onFailure = {
                showFailureFallback()
            }).also { activity.setContentView(it); it.loadUrl(SETUP_PAGE) }
            start()
        } catch (error: Exception) {
            DiagnosticLog.exception("Setup", error)
            showFailureFallback()
        }
    }

    private fun start() {
        if (disposed || job?.isActive == true) return
        state = SetupState()
        render()
        job = activity.lifecycleScope.launch {
            try {
                EnvironmentInstaller.install(activity) { next ->
                    withContext(Dispatchers.Main.immediate) { state = next; render() }
                }
                completeIfReady()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                DiagnosticLog.exception("Setup", error)
                state = state.copy(error = error.message?.take(240) ?: "Erro ao preparar o ambiente.")
                render()
            }
        }
    }

    private fun completeIfReady() {
        if (loaded && !disposed && state.ready && EnvironmentInstaller.isReady(activity)) onReady()
    }

    private fun render() {
        if (loaded && !disposed) web?.evaluateJavascript("window.renderSetup && window.renderSetup(${state.json()});", null)
    }

    private fun showFailureFallback() {
        if (disposed) return
        job?.cancel()
        job = null
        releaseWebView()
        activity.setContentView(setupFailureView(activity) { show() })
    }

    private fun releaseWebView() {
        loaded = false
        web?.let { it.stopLoading(); (it.parent as? android.view.ViewGroup)?.removeView(it); it.destroy() }
        web = null
    }

    fun dispose() {
        disposed = true
        job?.cancel()
        releaseWebView()
    }
}
