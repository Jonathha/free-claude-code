package com.example.fcc.auth

import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient

internal fun DeepSeekWebBridge.createDeepSeekWebChromeClient(): WebChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                    val msg = consoleMessage?.message().orEmpty()
                    if (consoleMessage?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                        logBuffer.warn("DeepSeek-JS", msg.take(240))
                    }
                    return false
                }
            }
