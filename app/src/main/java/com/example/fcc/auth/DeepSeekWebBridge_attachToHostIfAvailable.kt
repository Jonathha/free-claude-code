package com.example.fcc.auth

import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout

internal fun DeepSeekWebBridge.attachToHostIfAvailable(wv: WebView) {
        val visibleHost = verificationHost
        val host = visibleHost ?: hostContainerRef?.get() ?: return
        if (wv.parent === host) return
        (wv.parent as? ViewGroup)?.let { prev ->
            runCatching { prev.removeView(wv) }
        }
        runCatching {
            host.addView(
                wv,
                if (visibleHost != null) {
                    FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                } else {
                    FrameLayout.LayoutParams(1080, 1920)
                },
            )
        }
    }
