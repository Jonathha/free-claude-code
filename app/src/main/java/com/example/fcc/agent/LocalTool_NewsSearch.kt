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

internal suspend fun LocalToolExecutor.executeNewsSearch(query: String, days: Int): ToolExecutionResult {
    val now = System.currentTimeMillis()
    val candidates = mutableListOf<JsonObject>()
    val failures = mutableListOf<String>()
    val domains = newsSiteDomains(query)
    for (url in newsFeedUrls(query, days)) {
        try {
            val request = publicRssRequest(url)
            http.newCall(request).apply { timeout().timeout(12, TimeUnit.SECONDS) }.executeForTool { response ->
                if (!response.isSuccessful) {
                    failures += "${url.host}: HTTP ${response.code}"
                    return@executeForTool
                }
                val items = response.peekBody(512 * 1024L).byteStream().use {
                    parseWebSearchRss(it, 60)
                }
                candidates += recentNewsItems(
                    items.filterIsInstance<JsonObject>().filter { matchesNewsSiteScope(it, domains) },
                    now, days, "",
                )
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            failures += "${url.host}: ${error.javaClass.simpleName}"
        }
    }
    val results = selectNewsItems(candidates, limit = if (domains.isEmpty()) 20 else 12)
    if (results.isEmpty()) return ToolExecutionResult(false,
        "Nenhuma matéria com data de publicação dentro das últimas ${days * 24} horas e do tema consultado. " +
            failures.joinToString("; ").take(500) +
            " Refine o tema ou consulte o RSS de um veículo público; não use notícias antigas como atuais.",
        stepTitle = "Pesquisa sem notícias")
    return ToolExecutionResult(true, JsonArray(results).toString(), stepTitle = "Pesquisa concluída",
        stepDetail = "${results.size} resultado(s)")
}
