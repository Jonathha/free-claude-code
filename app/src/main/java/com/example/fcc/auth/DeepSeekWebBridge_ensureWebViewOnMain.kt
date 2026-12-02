package com.example.fcc.auth

import android.view.View
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView

internal fun DeepSeekWebBridge.ensureWebViewOnMain(): WebView {
        bgWebView?.let { return it }
        val wv = WebView(context.applicationContext).apply {
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            settings.userAgentString = settings.userAgentString
                .replace("; wv", "")
                .replace(Regex("""\s*Version/\d+(?:\.\d+)+"""), "")
            val wSpec = View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)
            val hSpec = View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY)
            measure(wSpec, hSpec)
            layout(0, 0, 1080, 1920)
            onResume()
            resumeTimers()
            addJavascriptInterface(this@ensureWebViewOnMain.createDeepSeekJavascriptInterface(), "FccDeepSeekBg")
            webChromeClient = this@ensureWebViewOnMain.createDeepSeekWebChromeClient()
            webViewClient = this@ensureWebViewOnMain.createDeepSeekWebViewClient()
        }
        attachToHostIfAvailable(wv)
        bgWebView = wv
        return wv
    }
