package com.example.fcc.auth

import android.webkit.JavascriptInterface

internal fun DeepSeekWebBridge.createDeepSeekJavascriptInterface(): Any =
object {
                @JavascriptInterface
                fun isRequestActive(reqId: String): Boolean = activeStreams.containsKey(reqId)

                @JavascriptInterface
                fun claimSubmission(reqId: String): Boolean = synchronized(activeStreams) {
                    if (!activeStreams.containsKey(reqId) || !submittedRequests.add(reqId)) false
                    else {
                        val pending = pendingTurn
                        if (pending != null && DeepSeekWebFingerprint.sha256Hex(configStore.current().deepseekWebToken) != pending.accountKey) {
                            submittedRequests.remove(reqId)
                            activeStreams[reqId]?.trySend(DeepSeekStreamEvent.Error("A conta DeepSeek mudou antes do envio."))
                            return@synchronized false
                        }
                        if (pending?.scope != null && pending.localRun?.isEdit == false && pending.promptHash != null) {
                            val saved = messageLinks.saveObserved(pending.scope, pending.modelId, pending.accountKey,
                                DeepSeekObservedSubmission(pending.key, requireNotNull(pending.systemKey),
                                    pending.expectedChatId, pending.promptHash, pending.messageLink?.fullPrompt == true))
                            if (!saved) {
                                submittedRequests.remove(reqId)
                                activeStreams[reqId]?.trySend(DeepSeekStreamEvent.Error("Não foi possível guardar o estado do envio DeepSeek."))
                                return@synchronized false
                            }
                        }
                        pending?.localRun?.unconfirmedSubmission = true
                        true
                    }
                }

                @JavascriptInterface
                fun claimContinuation(reqId: String): Boolean = claimNativeContinuation(reqId)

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
                    val channel = activeStreams[reqId] ?: return
                    val isAuth = message.startsWith(AUTH_ERR_PREFIX)
                    val clean = message.removePrefix(AUTH_ERR_PREFIX).trim()
                    val event = DeepSeekStreamEvent.Error(clean, isAuth)
                    if (deepSeekErrorHttpStatus(event) == 401) {
                        pageLoginRequired = true
                        pageReadyOk = false
                    }
                    logBuffer.warn("DeepSeek-Web", clean)
                    channel.trySend(event)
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
