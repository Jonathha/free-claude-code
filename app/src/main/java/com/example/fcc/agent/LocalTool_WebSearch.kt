package com.example.fcc.agent

import android.text.Html
import kotlinx.coroutines.CancellationException
import android.util.Xml
import kotlinx.serialization.json.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.concurrent.TimeUnit
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream

internal suspend fun LocalToolExecutor.executeWebSearch(args: JsonObject): ToolExecutionResult {
    fun optional(name: String) = args[name]?.takeUnless { it == JsonNull }
    val query = if ("query" !in args) "" else (args["query"] as? JsonPrimitive)
        ?.takeIf { it.isString }?.content?.trim()
        ?: return ToolExecutionResult(false, "Informe query como texto; para manchetes gerais use uma string vazia.",
            stepTitle = "Pesquisa inválida")
    val modeArg = optional("mode")
    val providerArg = optional("provider")
    val daysInput = optional("days")
    val mode = (modeArg as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.lowercase()?.ifEmpty { "web" } ?: "web"
    val daysArg = daysInput as? JsonPrimitive
    val days = daysArg?.intOrNull ?: 1
    val provider = (providerArg as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.lowercase()?.ifEmpty { "auto" } ?: "auto"
    if (mode !in setOf("web", "news") || (modeArg != null && (modeArg as? JsonPrimitive)?.isString != true) ||
        (mode == "news" && daysInput != null && (daysArg == null || daysArg.intOrNull == null || days !in 1..30)) ||
        (providerArg != null && ((providerArg as? JsonPrimitive)?.isString != true || provider !in setOf("auto", "bing", "duckduckgo"))))
        return ToolExecutionResult(false, "Use mode web ou news; em news, days deve ser um inteiro de 1 a 30. Provider: auto, bing ou duckduckgo. Em web, days é ignorado; em news, provider não altera a fonte.", stepTitle = "Pesquisa inválida")
    if ((query.isBlank() && mode != "news") || query.length > 600 || query.split(Regex("\\s+")).size > 75)
        return ToolExecutionResult(false, "Consulta vazia ou acima do limite de pesquisa.", stepTitle = "Pesquisa inválida")
    if (secretRedactor.redact(query) != query || LOCAL_TOOL_SECRET_PLACEHOLDER_PATTERN.containsMatchIn(query))
        return ToolExecutionResult(false, "Não envie credenciais em consultas públicas.", stepTitle = "Pesquisa bloqueada")
    if (mode == "news") return executeNewsSearch(query, days)
    if (provider == "duckduckgo") return executeAlternateWebSearch(query)
    val primary = executeBingWebSearch(query)
    if (primary.ok || provider == "bing") return primary
    val alternate = executeAlternateWebSearch(query)
    return if (alternate.ok) alternate else alternate.copy(output = primary.output + "\n" + alternate.output)
}

private suspend fun LocalToolExecutor.executeBingWebSearch(query: String): ToolExecutionResult {
    val url = "https://www.bing.com/search".toHttpUrl().newBuilder()
        .addQueryParameter("q", query).addQueryParameter("format", "rss").build()
    return runCatching {
        val request = publicRssRequest(url)
        http.newCall(request).apply { timeout().timeout(15, TimeUnit.SECONDS) }.executeForTool { response ->
            if (!response.isSuccessful) return@executeForTool ToolExecutionResult(false,
                "Pesquisa retornou HTTP ${response.code}. Use outra fonte pública.", stepTitle = "Falha na pesquisa")
            val results = response.peekBody(512 * 1024L).byteStream().use { parseWebSearchRss(it, maxResults = 12) }
            if (results.isEmpty()) return@executeForTool ToolExecutionResult(false,
                "A busca web não retornou resultados. Refine os termos ou consulte outra fonte pública com fetch_url; para notícias use mode=news.", stepTitle = "Pesquisa sem resultados")
            ToolExecutionResult(true, results.toString(), stepTitle = "Pesquisa concluída",
                stepDetail = "${results.size} resultado(s)")
        }
    }.getOrElse {
        if (it is CancellationException) throw it
        ToolExecutionResult(false, "Falha ao consultar ou interpretar a pesquisa pública. Use outra fonte disponível.",
        stepTitle = "Erro de pesquisa") }
}

internal fun parseWebSearchRss(input: InputStream, maxResults: Int = 8, fallbackSource: String? = null): JsonArray {
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
    parser.setInput(input, null)
    require(parser.nextTag() == XmlPullParser.START_TAG && parser.name == "rss")
    val fields = setOf("title", "link", "description", "pubDate", "source")
    var channelSeen = false
    var item: MutableMap<String, String>? = null
    val results = mutableListOf<JsonObject>()
    while (parser.next() != XmlPullParser.END_DOCUMENT) {
        if (parser.eventType == XmlPullParser.START_TAG) {
            when {
                parser.depth == 2 && parser.name == "channel" -> channelSeen = true
                channelSeen && parser.depth == 3 && parser.name == "item" -> item = mutableMapOf()
                parser.depth == 4 && item != null && parser.name in fields -> {
                    val field = parser.name
                    if (field == "source") parser.getAttributeValue(null, "url")?.let { item["source_url"] = it }
                    item[field] = parser.nextText().trim()
                }
            }
        } else if (parser.eventType == XmlPullParser.END_TAG && parser.depth == 3 && parser.name == "item") {
            val entry = item
            val link = entry?.get("link")?.toHttpUrlOrNull()
            if (entry != null && link != null) results.add(buildJsonObject {
                put("url", link.toString())
                put("title", entry["title"].orEmpty().take(300))
                put("description", webSearchSnippet(entry["description"].orEmpty()))
                entry["pubDate"]?.takeIf(String::isNotBlank)?.let { put("published_at", it.take(100)) }
                (entry["source"]?.takeIf(String::isNotBlank) ?: fallbackSource)?.let { put("source", it.take(160)) }
                entry["source_url"]?.toHttpUrlOrNull()?.let { put("source_url", it.toString()) }
                if (isNewsAggregatorLink(link)) put("link_kind", "aggregator")
            })
            item = null
            if (results.size >= maxResults) break
        }
    }
    require(channelSeen)
    return JsonArray(results)
}

private val WEB_SEARCH_WHITESPACE = Regex("\\s+")

private fun webSearchSnippet(raw: String): String {
    val plain = if ('<' in raw || '&' in raw) Html.fromHtml(raw, Html.FROM_HTML_MODE_COMPACT).toString() else raw
    return plain.replace(WEB_SEARCH_WHITESPACE, " ").trim().take(800)
}
