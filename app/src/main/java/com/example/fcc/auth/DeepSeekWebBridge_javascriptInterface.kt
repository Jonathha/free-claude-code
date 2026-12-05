package com.example.fcc.auth

import android.webkit.JavascriptInterface

internal fun DeepSeekWebBridge.createDeepSeekJavascriptInterface(): Any =
object {
                @JavascriptInterface
                fun onStreamOpen(reqId: String) {
                    activeStreams[reqId]?.trySend(DeepSeekStreamEvent.Open)
                }

                @JavascriptInterface
                fun onStreamLine(reqId: String, line: String) {
                    activeStreams[reqId]?.trySend(DeepSeekStreamEvent.Line(line))
                }

                @JavascriptInterface
                fun onStreamDone(reqId: String) {
                    activeStreams[reqId]?.trySend(DeepSeekStreamEvent.Done)
                }

                @JavascriptInterface
                fun onStreamError(reqId: String, message: String) {
                    val isAuth = message.startsWith(AUTH_ERR_PREFIX)
                    val clean = message.removePrefix(AUTH_ERR_PREFIX).trim()
                    logBuffer.warn("DeepSeek-Web", clean)
                    activeStreams[reqId]?.trySend(DeepSeekStreamEvent.Error(clean, isAuth))
                }

                @JavascriptInterface
                fun onEditPrepared(reqId: String, hash: String): Boolean {
                    if (!activeStreams.containsKey(reqId)) return false
                    if (!hash.matches(Regex("[a-f0-9]{64}"))) return false
                    val link = pendingTurn?.messageLink ?: return false
                    if (!link.run.isEdit || !link.run.remoteEditAttempted) return false
                    link.promptHash = hash
                    return true
                }

                @JavascriptInterface
                fun onDiag(reqId: String, message: String) {
                    logBuffer.info("DeepSeek-Web", "[$reqId] $message")
                }
            }
