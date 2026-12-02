package com.example.fcc.agent

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaTypeOrNull

internal fun LocalToolExecutor.performFetchUrlRequest(
    url: String,
    method: String,
    hasSecretPlaceholders: Boolean,
    resolved: com.example.fcc.secrets.SecretHttpRequest,
): ToolExecutionResult {
        val httpClient = if (hasSecretPlaceholders) secretHttp else http
        return runCatching {
            val builder = Request.Builder().url(resolved.url)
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
            httpClient.newCall(builder.build()).execute().use { resp ->
                val text = resp.peekBody(64 * 1024L).string().take(16_000)
                val payload = buildJsonObject {
                    put("status", resp.code)
                    put("final_url", resp.request.url.toString())
                    put("content_type", resp.header("Content-Type").orEmpty())
                    put("body", secretRedactor.redact(text))
                }
                ToolExecutionResult(
                    ok = resp.isSuccessful,
                    output = payload.toString(),
                    stepTitle = if (resp.isSuccessful) "Página acessada" else "HTTP ${resp.code}",
                    stepDetail = url.take(60),
                )
            }
        }.getOrElse { err ->
            ToolExecutionResult(
                ok = false,
                output = secretRedactor.redact("Falha na requisição: ${err.message ?: err.javaClass.simpleName}"),
                stepTitle = "Erro de rede",
                stepDetail = url.take(60),
            )
        }
}
