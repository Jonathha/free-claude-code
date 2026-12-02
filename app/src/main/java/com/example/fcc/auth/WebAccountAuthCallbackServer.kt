package com.example.fcc.auth

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing

internal fun WebAccountAuthManager.startOpenAiCallbackServer(onCallbackUrl: ((String) -> Unit)?): Int {
        var chosenPort = 1455
        for (candidate in listOf(1455, 1457)) {
            val started = runCatching {
                val srv = embeddedServer(CIO, port = candidate, host = "127.0.0.1") {
                    routing {
                        get("/auth/callback") {
                            val code = call.request.queryParameters["code"].orEmpty()
                            val st = call.request.queryParameters["state"].orEmpty()
                            val err = call.request.queryParameters["error"]
                            val fullUrl = "http://localhost:$candidate/auth/callback?code=${urlEnc(code)}&state=${urlEnc(st)}" +
                                (err?.let { "&error=${urlEnc(it)}" } ?: "")
                            if (err != null) {
                                call.respondText(
                                    "<html><body style='font-family:sans-serif;padding:24px'><h2>Falha ao conectar</h2><p>$err</p></body></html>",
                                    ContentType.Text.Html,
                                    HttpStatusCode.BadRequest,
                                )
                            } else {
                                call.respondText(
                                    "<html><body style='font-family:sans-serif;padding:24px'><h2>ChatGPT conectado!</h2><p>Você já pode voltar para o Free Claude Code.</p></body></html>",
                                    ContentType.Text.Html,
                                    HttpStatusCode.OK,
                                )
                            }
                            onCallbackUrl?.invoke(fullUrl)
                        }
                    }
                }
                srv.start(wait = false)
                callbackServer = srv
                chosenPort = candidate
            }.isSuccess
            if (started) break
        }
        return chosenPort
}
