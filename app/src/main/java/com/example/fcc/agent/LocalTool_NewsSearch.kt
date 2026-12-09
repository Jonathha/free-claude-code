package com.example.fcc.agent

import kotlinx.serialization.json.*
import kotlinx.coroutines.CancellationException
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.concurrent.TimeUnit

internal fun newsSearchUrl(query: String, days: Int, international: Boolean = true): HttpUrl {
    val path = if (query.isBlank()) "/rss/headlines/section/topic/WORLD" else "/rss/search"
    return ("https://news.google.com" + path).toHttpUrl().newBuilder()
        .apply { if (query.isNotBlank()) addQueryParameter("q", "$query when:${days}d") }
        .addQueryParameter("hl", if (international) "en-US" else "pt-BR")
        .addQueryParameter("gl", if (international) "US" else "BR")
        .addQueryParameter("ceid", if (international) "US:en" else "BR:pt-419").build()
}

private val newsSiteScope = Regex("""(?:^|\s)site:([a-z0-9-]+(?:\.[a-z0-9-]+)+)(?=\s|$)""", RegexOption.IGNORE_CASE)

internal fun newsSiteDomains(query: String): Set<String> =
    newsSiteScope.findAll(query).map { it.groupValues[1].lowercase() }.toSet()

internal fun newsFeedUrls(query: String, days: Int): List<HttpUrl> =
    if (newsSiteDomains(query).isNotEmpty()) listOf(newsSearchUrl(query, days, international = false))
    else listOf(newsSearchUrl(query, days), newsSearchUrl(query, days, international = false))

internal fun matchesNewsSiteScope(item: JsonObject, domains: Set<String>): Boolean {
    if (domains.isEmpty()) return true
    val destinationField = if ((item["link_kind"] as? JsonPrimitive)?.content == "aggregator") "source_url" else "url"
    val host = (item[destinationField] as? JsonPrimitive)?.content?.toHttpUrlOrNull()?.host ?: return false
    return domains.any { host == it || host.endsWith(".$it") }
}

internal fun directNewsFeeds(domains: Set<String>): List<Pair<HttpUrl, String>> {
    val feeds = listOf(
        Triple("https://feeds.bbci.co.uk/news/world/rss.xml", "BBC News", setOf("bbc.com", "bbc.co.uk")),
        Triple("https://www.aljazeera.com/xml/rss/all.xml", "Al Jazeera", setOf("aljazeera.com")),
        Triple("https://agenciabrasil.ebc.com.br/rss/ultimasnoticias/feed.xml", "Agência Brasil", setOf("agenciabrasil.ebc.com.br")),
    )
    return feeds.filter { (_, _, publishers) ->
        domains.isEmpty() || publishers.any { publisher ->
            domains.any { domain -> publisher == domain || publisher.endsWith(".$domain") }
        }
    }.map { (url, source, _) -> url.toHttpUrl() to source }
}

internal suspend fun LocalToolExecutor.executeNewsSearch(query: String, days: Int): ToolExecutionResult {
    val now = System.currentTimeMillis()
    val candidates = mutableListOf<JsonObject>()
    val failures = mutableListOf<String>()
    val domains = newsSiteDomains(query)
    var successfulFeeds = 0
    suspend fun readFeed(url: HttpUrl, source: String?, terms: String): Boolean {
        val started = System.nanoTime()
        var status = "falha"
        var stopHost = false
        var accepted = 0
        try {
            val request = publicRssRequest(url)
            http.newCall(request).apply { timeout().timeout(12, TimeUnit.SECONDS) }.executeForTool { response ->
                if (!response.isSuccessful) {
                    failures += "${url.host}: HTTP ${response.code}"
                    status = "HTTP ${response.code}"
                    stopHost = response.code == 429 || response.header("Retry-After") != null
                    return@executeForTool
                }
                val items = response.peekBody(512 * 1024L).byteStream().use {
                    parseWebSearchRss(it, 60, fallbackSource = source)
                }
                val recent = recentNewsItems(
                    items.filterIsInstance<JsonObject>().filter { matchesNewsSiteScope(it, domains) },
                    now, days, terms,
                )
                candidates += recent
                accepted = recent.size
                successfulFeeds++
                status = "ok"
            }
        } catch (error: Exception) {
            if (error is CancellationException) {
                status = "cancelado"
                throw error
            }
            status = error.javaClass.simpleName
            failures += "${url.host}: $status"
        } finally {
            com.example.fcc.diagnostics.DiagnosticLog.record(
                if (status == "ok" || status == "cancelado") "INFO" else "WARN", "Pesquisa",
                "RSS | host=${url.host} | resultado=$status | aceitos=$accepted | duração ms=${(System.nanoTime() - started) / 1_000_000} | LocalTool_NewsSearch.kt:executeNewsSearch",
            )
        }
        return stopHost
    }
    for (url in newsFeedUrls(query, days)) {
        if (readFeed(url, null, "")) break
    }
    if (candidates.isEmpty()) {
        val terms = newsSiteScope.replace(query, " ").trim()
        for ((url, source) in directNewsFeeds(domains)) readFeed(url, source, terms)
    }
    val results = selectNewsItems(candidates, limit = if (domains.isEmpty()) 20 else 12)
    if (results.isEmpty()) return ToolExecutionResult(false,
        (if (successfulFeeds == 0) "Não foi possível consultar os feeds de notícias. "
         else "Os feeds acessíveis não retornaram matérias verificáveis dentro das últimas ${days * 24} horas e do recorte consultado. ") +
            failures.joinToString("; ").take(500) +
            " Não repita a mesma consulta se houver HTTP 429; consulte uma fonte pública independente ou o RSS do site solicitado. Não use notícias antigas como atuais.",
        stepTitle = if (successfulFeeds == 0) "Pesquisa indisponível" else "Pesquisa sem notícias")
    return ToolExecutionResult(true, JsonArray(results).toString(), stepTitle = "Pesquisa concluída",
        stepDetail = "${results.size} resultado(s)")
}
