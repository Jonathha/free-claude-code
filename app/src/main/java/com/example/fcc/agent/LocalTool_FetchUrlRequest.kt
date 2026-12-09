package com.example.fcc.agent

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaTypeOrNull

internal suspend fun LocalToolExecutor.performFetchUrlRequest(
    url: String,
    method: String,
    hasSecretPlaceholders: Boolean,
    resolved: com.example.fcc.secrets.SecretHttpRequest,
    readPageText: Boolean = false,
): ToolExecutionResult {
        val httpClient = if (hasSecretPlaceholders) secretHttp else http
        return runCatching {
            val builder = Request.Builder().url(resolved.url)
            if (readPageText) {
                builder.header("User-Agent", PUBLIC_READER_USER_AGENT)
                builder.header("Accept", "text/html, application/xhtml+xml, text/plain, application/xml, application/json;q=0.9, */*;q=0.8")
            }
            resolved.headers.forEach { (name, value) -> builder.header(name, value) }
            val contentType = resolved.headers.entries
                .firstOrNull { it.key.equals("content-type", ignoreCase = true) }
                ?.value ?: "text/plain; charset=utf-8"
            val body = when {
                resolved.body != null -> resolved.body.toRequestBody(contentType.toMediaTypeOrNull())
                method == "POST" || method == "PUT" || method == "PATCH" -> "".toRequestBody(null)
                else -> null
            }
            builder.method(method, body)
            httpClient.newCall(builder.build()).executeForTool { resp ->
                val html = if (readPageText && isHtmlResponse(resp.header("Content-Type"))) readPublicHtml(resp) else null
                val text = html?.text ?: resp.peekBody(64 * 1024L).string().take(16_000)
                val payload = buildJsonObject {
                    put("status", resp.code)
                    put("final_url", resp.request.url.toString())
                    put("content_type", resp.header("Content-Type").orEmpty())
                    put("body", secretRedactor.redact(text))
                    if (readPageText) put("body_format", if (html != null) "text" else "raw")
                    if (html != null) {
                        put("body_truncated", html.truncated)
                        html.title?.let { put("title", it) }
                        html.siteName?.let { put("source", it) }
                        html.description?.let { put("description", it) }
                        html.publishedAt?.let { put("published_at", it) }
                        html.canonicalUrl?.let { put("canonical_url", it) }
                        if (html.text.isBlank()) put("notice", "HTML sem texto legível nesta resposta HTTP; pode depender de JavaScript. Não há evidência suficiente do conteúdo.")
                    }
                }
                ToolExecutionResult(
                    ok = resp.isSuccessful,
                    output = payload.toString(),
                    stepTitle = if (resp.isSuccessful) "Página acessada" else "HTTP ${resp.code}",
                    stepDetail = url.take(60),
                )
            }
        }.getOrElse { err ->
            if (err is CancellationException) throw err
            ToolExecutionResult(
                ok = false,
                output = secretRedactor.redact("Falha na requisição: ${err.message ?: err.javaClass.simpleName}"),
                stepTitle = "Erro de rede",
                stepDetail = url.take(60),
            )
        }
}
