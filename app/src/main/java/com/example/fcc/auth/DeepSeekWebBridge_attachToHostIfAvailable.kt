package com.example.fcc.auth

import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout

internal fun DeepSeekWebBridge.attachToHostIfAvailable(wv: WebView) {
        val host = hostContainerRef?.get() ?: return
        if (wv.parent === host) return
        (wv.parent as? ViewGroup)?.let { prev ->
            runCatching { prev.removeView(wv) }
        }
        runCatching {
            host.addView(
                wv,
                FrameLayout.LayoutParams(1080, 1920),
            )
        }
    }
