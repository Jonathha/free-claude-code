package com.example.fcc.agent

import kotlinx.serialization.json.*
import kotlinx.coroutines.CancellationException
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.ByteArrayInputStream
import java.util.concurrent.TimeUnit

internal suspend fun LocalToolExecutor.executeAlternateWebSearch(query: String): ToolExecutionResult = runCatching {
    val request = Request.Builder().url("https://html.duckduckgo.com/html/")
        .header("User-Agent", PUBLIC_READER_USER_AGENT).header("Accept", "text/html")
        .post(FormBody.Builder().add("q", query).build()).build()
    http.newCall(request).apply { timeout().timeout(15, TimeUnit.SECONDS) }.executeForTool { response ->
        if (!response.isSuccessful) return@executeForTool ToolExecutionResult(false,
            "Busca alternativa retornou HTTP ${response.code}. Consulte outra fonte pública.", stepTitle = "Falha na pesquisa")
        val body = response.peekBody(512 * 1024L).bytes()
        val doc = ByteArrayInputStream(body).use {
            Jsoup.parse(it, response.body?.contentType()?.charset()?.name(), response.request.url.toString())
        }
        val results = parseAlternateWebSearch(doc)
        if (results.isEmpty()) return@executeForTool ToolExecutionResult(false,
            "Busca alternativa sem resultados legíveis (página vazia, formato alterado ou verificação de acesso). Não repita sem mudar a abordagem.",
            stepTitle = "Pesquisa sem resultados")
        ToolExecutionResult(true, results.toString(), stepTitle = "Pesquisa concluída", stepDetail = "${results.size} resultado(s)")
    }
}.getOrElse {
    if (it is CancellationException) throw it
    ToolExecutionResult(false, "Falha na busca alternativa (${it.javaClass.simpleName}). Consulte outra fonte pública.",
    stepTitle = "Erro de pesquisa") }

internal fun parseAlternateWebSearch(doc: Document): JsonArray {
    val results = mutableListOf<JsonObject>()
    val seen = mutableSetOf<String>()
    for (result in doc.select(".result")) {
        val anchor = result.selectFirst("a.result__a") ?: continue
        val link = anchor.absUrl("href").toHttpUrlOrNull() ?: continue
        val host = link.host
        val url = if ((host == "duckduckgo.com" || host.endsWith(".duckduckgo.com")) && link.encodedPath == "/l/")
            link.queryParameter("uddg")?.toHttpUrlOrNull() ?: continue else link
        val title = anchor.text().take(300)
        if (title.isBlank() || !seen.add(url.toString())) continue
        results += buildJsonObject {
            put("url", url.toString())
            put("title", title)
            put("description", result.selectFirst(".result__snippet")?.text().orEmpty().take(800))
        }
        if (results.size >= 12) break
    }
    return JsonArray(results)
}
