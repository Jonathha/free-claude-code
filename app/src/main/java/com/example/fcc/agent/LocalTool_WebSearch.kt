package com.example.fcc.agent

import android.text.Html
import android.util.Xml
import kotlinx.serialization.json.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream

internal fun LocalToolExecutor.executeWebSearch(args: JsonObject): ToolExecutionResult {
    val query = (args["query"] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty().trim()
    if (query.isBlank() || query.length > 600 || query.split(Regex("\\s+")).size > 75)
        return ToolExecutionResult(false, "Consulta vazia ou acima do limite de pesquisa.", stepTitle = "Pesquisa inválida")
    if (secretRedactor.redact(query) != query || LOCAL_TOOL_SECRET_PLACEHOLDER_PATTERN.containsMatchIn(query))
        return ToolExecutionResult(false, "Não envie credenciais em consultas públicas.", stepTitle = "Pesquisa bloqueada")
    val url = "https://www.bing.com/search".toHttpUrl().newBuilder()
        .addQueryParameter("q", query).addQueryParameter("format", "rss").build()
    return runCatching {
        val request = Request.Builder().url(url).header("Accept", "application/rss+xml, application/xml, text/xml").build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use ToolExecutionResult(false,
                "Pesquisa retornou HTTP ${response.code}. Use outra fonte pública.", stepTitle = "Falha na pesquisa")
            val results = response.peekBody(512 * 1024L).byteStream().use(::parseWebSearchRss)
            ToolExecutionResult(true, results.toString(), stepTitle = "Pesquisa concluída",
                stepDetail = "${results.size} resultado(s)")
        }
    }.getOrElse { ToolExecutionResult(false, "Falha ao consultar ou interpretar a pesquisa pública. Use outra fonte disponível.",
        stepTitle = "Erro de pesquisa") }
}

internal fun parseWebSearchRss(input: InputStream): JsonArray {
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
                parser.depth == 4 && item != null && parser.name in fields ->
                    item[parser.name] = parser.nextText().trim()
            }
        } else if (parser.eventType == XmlPullParser.END_TAG && parser.depth == 3 && parser.name == "item") {
            val entry = item
            val link = entry?.get("link")?.toHttpUrlOrNull()
            if (entry != null && link != null) results.add(buildJsonObject {
                put("url", link.toString())
                put("title", entry["title"].orEmpty().take(300))
                put("description", webSearchSnippet(entry["description"].orEmpty()))
                entry["pubDate"]?.takeIf(String::isNotBlank)?.let { put("published_at", it.take(100)) }
                entry["source"]?.takeIf(String::isNotBlank)?.let { put("source", it.take(160)) }
            })
            item = null
            if (results.size == 8) break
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
