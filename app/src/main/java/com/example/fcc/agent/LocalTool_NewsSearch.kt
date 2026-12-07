package com.example.fcc.agent

import kotlinx.serialization.json.*
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.util.concurrent.TimeUnit

private data class NewsFeed(val url: HttpUrl, val source: String? = null)

internal fun newsSearchUrl(query: String, days: Int): HttpUrl {
    val path = if (query.isBlank()) "/rss" else "/rss/search"
    return ("https://news.google.com" + path).toHttpUrl().newBuilder()
        .apply { if (query.isNotBlank()) addQueryParameter("q", "$query when:${days}d") }
        .addQueryParameter("hl", "pt-BR").addQueryParameter("gl", "BR")
        .addQueryParameter("ceid", "BR:pt-419").build()
}

private val publisherNewsFeeds = listOf(
    NewsFeed("https://agenciabrasil.ebc.com.br/rss/ultimasnoticias/feed.xml".toHttpUrl(), "Agência Brasil"),
    NewsFeed("https://g1.globo.com/rss/g1/".toHttpUrl(), "g1"),
)

internal fun LocalToolExecutor.executeNewsSearch(query: String, days: Int): ToolExecutionResult {
    val now = System.currentTimeMillis()
    val candidates = mutableListOf<JsonObject>()
    val failures = mutableListOf<String>()
    val feeds = listOf(NewsFeed(newsSearchUrl(query, days))) + publisherNewsFeeds
    for (feed in feeds) {
        try {
            val request = publicRssRequest(feed.url)
            http.newCall(request).apply { timeout().timeout(12, TimeUnit.SECONDS) }.execute().use { response ->
                if (!response.isSuccessful) {
                    failures += "${feed.url.host}: HTTP ${response.code}"
                    return@use
                }
                val items = response.peekBody(512 * 1024L).byteStream().use {
                    parseWebSearchRss(it, 60, feed.source)
                }
                candidates += recentNewsItems(items.filterIsInstance<JsonObject>(),
                    now, days, if (feed.source == null) "" else query)
            }
        } catch (error: Exception) {
            failures += "${feed.url.host}: ${error.javaClass.simpleName}"
        }
    }
    val results = selectNewsItems(candidates)
    if (results.isEmpty()) return ToolExecutionResult(false,
        "Nenhuma matéria com data de publicação dentro das últimas ${days * 24} horas e do tema consultado. " +
            failures.joinToString("; ").take(500) +
            " Refine o tema ou consulte o RSS de um veículo público; não use notícias antigas como atuais.",
        stepTitle = "Pesquisa sem notícias")
    return ToolExecutionResult(true, JsonArray(results).toString(), stepTitle = "Pesquisa concluída",
        stepDetail = "${results.size} resultado(s)")
}
