package com.example.fcc.agent

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.security.MessageDigest
import java.util.Locale

@Serializable
data class ResearchSource(
    val id: String,
    val url: String,
    val title: String,
    val siteName: String,
    val description: String? = null,
    val publishedAt: String? = null,
    val logoUrl: String? = null,
    val redirectAliases: List<String> = emptyList(),
    val alternateIds: List<String> = emptyList(),
    val publisherHost: String? = null,
)

internal class ResearchSourceRegistry(initial: List<ResearchSource> = emptyList()) {
    private val byId = linkedMapOf<String, ResearchSource>()
    private val byPage = mutableMapOf<String, String>()

    init {
        initial.forEach { source ->
            val url = publicSourceUrl(source.url) ?: return@forEach
            if (source.id !in byId && sourceIdentity(url) !in byPage) {
                byId[source.id] = source
                byPage[sourceIdentity(url)] = source.id
            }
        }
        for (source in byId.values) for (alias in source.redirectAliases) {
            publicSourceUrl(alias)?.let { byPage.putIfAbsent(sourceIdentity(it), source.id) }
        }
    }

    fun snapshot(): List<ResearchSource> = byId.values.toList()

    fun collectNative(rows: JsonArray) {
        rows.take(32).filterIsInstance<JsonObject>().forEach { searchSource(it) }
    }

    fun annotate(toolName: String, input: JsonObject, result: ToolExecutionResult): ToolExecutionResult {
        if (!result.ok || toolName !in setOf("web_search", "fetch_url", "run_terminal_command")) return result
        val payload = runCatching { Json.parseToJsonElement(result.output) }.getOrNull() ?: return result
        val annotated = when {
            toolName == "web_search" && payload is JsonArray -> JsonArray(payload.map { row ->
                if (row !is JsonObject) row else withSourceId(row, searchSource(row))
            })
            toolName == "fetch_url" && payload is JsonObject -> {
                val page = withSourceId(payload, fetchSource(input, payload))
                val rows = if (publicFetchUrls(input, payload) != null)
                    structuredResearchRows(payload.string("body"), allowJson = false) else null
                withResearchRows(page, rows)
            }
            toolName == "run_terminal_command" && payload is JsonObject -> {
                // Only structured public research output; never infer articles from arbitrary shell text.
                val publicCommand = input.string("command")?.let { "https://" in it || "http://" in it } == true
                val complete = (payload["exit_code"] as? JsonPrimitive)?.intOrNull == 0 &&
                    (payload["timed_out"] as? JsonPrimitive)?.booleanOrNull != true &&
                    (payload["output_complete"] as? JsonPrimitive)?.booleanOrNull != false
                if (!publicCommand || !complete) return result
                withResearchRows(payload, structuredResearchRows(payload.string("stdout"), allowJson = true))
            }
            else -> return result
        }
        return if (annotated == payload) result else result.copy(output = annotated.toString())
    }

    private fun withResearchRows(payload: JsonObject, rows: JsonArray?): JsonObject {
        if (rows == null) return payload
        val references = rows.take(32).filterIsInstance<JsonObject>().mapNotNull { row ->
            val url = row.string("url") ?: return@mapNotNull null
            val id = searchSource(row) ?: return@mapNotNull null
            buildJsonObject {
                put("source_id", id)
                put("url", url)
                put("title", row.string("title")?.take(300).orEmpty())
                if (row.string("link_kind") == "aggregator") put("link_kind", "aggregator")
            }
        }
        if (references.isEmpty()) return payload
        return JsonObject(payload + ("research_sources" to JsonArray(references)))
    }

    private fun searchSource(row: JsonObject): String? {
        val url = publicSourceUrl(row.string("url")) ?: return null
        if (row.string("link_kind") == "aggregator" && !isGoogleNewsArticle(url)) return null
        val title = publicationTitle(row.string("title")) ?: return null
        return register(url, row.string("url") ?: return null, title, row, fetch = false)
    }

    private fun fetchSource(input: JsonObject, row: JsonObject): String? {
        val (requestedPublic, finalPublic) = publicFetchUrls(input, row) ?: return null
        val requested = publicSourceUrl(requestedPublic.toString()) ?: return null
        val raw = row.string("final_url") ?: return null
        val url = publicSourceUrl(finalPublic.toString()) ?: return null
        // An unresolved aggregator landing page is not a read of the publisher's article.
        if (isGoogleNewsArticle(url)) return byPage[sourceIdentity(url)]
        val mediaType = row.string("content_type")?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
        if (mediaType !in setOf("text/html", "application/xhtml+xml", "text/plain", "application/pdf")) return null
        // A fetched page without reliable metadata may enrich an already registered search result,
        // but is not advertised as a new publication on the strength of a fallback title.
        val title = publicationTitle(row.string("title"))
            ?: byId[byPage[sourceIdentity(url)]]?.title
            ?: byId[byPage[sourceIdentity(requested)]]?.title
            ?: return null
        return register(url, raw, title, row, fetch = true, requested = requested)
    }

    private fun register(
        url: HttpUrl,
        raw: String,
        title: String,
        row: JsonObject,
        fetch: Boolean,
        requested: HttpUrl? = null,
    ): String {
        val key = sourceIdentity(url)
        val alias = requested?.let(::sourceIdentity)
        val finalId = byPage[key]
        val originalId = alias?.let(byPage::get)
        val id = finalId ?: originalId ?: nextId(key)
        // Avoid double-counting a searched URL later proven to redirect to an already-known page.
        // Keep former citation IDs resolvable, including output emitted before the redirect was read.
        val merged = originalId?.takeUnless { it == id }?.let(byId::remove)
        if (merged != null) {
            for ((page, owner) in byPage.toMap()) if (owner == merged.id) byPage[page] = id
        }
        val current = byId[id]
        val domain = url.host.removePrefix("www.")
        val publisherHost = if (isGoogleNewsArticle(url)) {
            safePublicUrl(row.string("source_url"))?.host?.removePrefix("www.")
                ?.takeUnless { it == domain } ?: current?.publisherHost
        } else null
        val siteName = row.string("source").clean(120) ?: current?.takeIf {
            it.publisherHost == (publisherHost ?: domain) || publicSourceUrl(it.url)?.host?.removePrefix("www.") == domain
        }?.siteName ?: publisherHost ?: domain
        val logo = row.string("logo_url")?.let { value ->
            value.toHttpUrlOrNull()?.takeIf {
                it.isHttps && it.username.isEmpty() && it.password.isEmpty() &&
                    it.host.removePrefix("www.") == (publisherHost ?: domain) && !value.isRedacted()
            }?.toString()
        }
        byId[id] = ResearchSource(
            id = id,
            url = if (current == null || fetch) raw else current.url,
            title = if (current == null || fetch) title else current.title,
            siteName = siteName,
            description = if (fetch) row.string("description").clean(800) ?: current?.description ?: merged?.description
                else current?.description ?: row.string("description").clean(800),
            publishedAt = if (fetch) row.string("published_at").clean(100) ?: current?.publishedAt ?: merged?.publishedAt
                else current?.publishedAt ?: row.string("published_at").clean(100),
            logoUrl = logo ?: current?.logoUrl,
            redirectAliases = (current?.redirectAliases.orEmpty() + merged?.redirectAliases.orEmpty() +
                listOfNotNull(alias?.takeUnless { it == key })).distinct(),
            alternateIds = (current?.alternateIds.orEmpty() + merged?.alternateIds.orEmpty() +
                listOfNotNull(merged?.id)).distinct(),
            publisherHost = publisherHost,
        )
        byPage[key] = id
        if (alias != null) byPage.putIfAbsent(alias, id)
        return id
    }

    private fun nextId(key: String): String {
        val hash = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(Locale.ROOT, it.toInt() and 0xff) }
        for (length in 12..hash.length step 4) {
            val id = "S${hash.take(length)}"
            if (!idInUse(id)) return id
        }
        // Bounded by the current response; handles even a theoretical full-hash collision.
        return generateSequence(1) { it + 1 }.map { "S${hash}${it.toString(16)}" }
            .first { !idInUse(it) }
    }

    private fun idInUse(id: String) = id in byId || byId.values.any { id in it.alternateIds }
}

private fun withSourceId(row: JsonObject, id: String?): JsonObject = JsonObject(
    (row - "source_id") + if (id == null) emptyMap() else mapOf("source_id" to JsonPrimitive(id))
)

private fun JsonObject.string(key: String): String? =
    (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun String.isRedacted(): Boolean = contains("[REDACTED]", true) || contains("{{secret:", true)

private fun String?.clean(limit: Int): String? = this?.trim()?.takeIf {
    it.isNotEmpty() && !it.isRedacted()
}?.take(limit)

private val sourceAssetSuffix = Regex("""\.(?:avif|bmp|css|gif|ico|jpeg|jpg|js|m4a|mp3|mp4|png|svg|webp|woff2?|xml)(?:/)?$""", RegexOption.IGNORE_CASE)
private val sourceNavigation = Regex("""^/?(?:category|categories|categoria|tag|tags|author|autor|authors|search|busca|feeds?|feed/rss)(?:/|$)""", RegexOption.IGNORE_CASE)
private val sourceNoiseTitle = Regex("""^(?:logo(?:tipo)?(?:\s|$)|favicon(?:\s|$)|(?:página inicial|home|menu|autores?|publicidade|advertisement|notícias|news|saiba o que hoje é notícia)$)""", RegexOption.IGNORE_CASE)
private val trackingFields = setOf("fbclid", "gclid", "msclkid", "igshid", "mc_cid", "mc_eid")
private val unsafeQueryFields = setOf("password", "passwd", "api_key", "apikey", "access_token", "token", "signature", "x-amz-signature")

private fun publicationTitle(candidate: String?): String? = candidate.clean(300)
    ?.takeUnless(sourceNoiseTitle::containsMatchIn)

private fun safePublicUrl(raw: String?): HttpUrl? {
    if (raw == null || raw.length > 4096 || raw.isRedacted()) return null
    val url = raw.toHttpUrlOrNull() ?: return null
    val host = url.host
    if (url.username.isNotEmpty() || url.password.isNotEmpty() ||
        host in setOf("t.co", "bit.ly", "tinyurl.com", "localhost") ||
        host.endsWith(".local") || host.endsWith(".localhost") || '.' !in host ||
        host.all { it.isDigit() || it == '.' } ||
        url.queryParameterNames.any { it.lowercase(Locale.ROOT) in unsafeQueryFields }) return null
    return url
}

private val googleNewsArticlePath = Regex("^/(?:rss/)?(?:articles|read)/[^/]+/?$")

private fun isGoogleNewsArticle(url: HttpUrl): Boolean =
    isNewsAggregatorLink(url) && googleNewsArticlePath.matches(url.encodedPath)

private fun publicSourceUrl(raw: String?): HttpUrl? {
    val url = safePublicUrl(raw) ?: return null
    if (isNewsAggregatorLink(url)) return url.takeIf(::isGoogleNewsArticle)
    val path = url.encodedPath
    if ((path == "/" && url.queryParameterNames.none { it in setOf("p", "id", "article", "story") }) ||
        sourceAssetSuffix.containsMatchIn(path) || sourceNavigation.containsMatchIn(path)) return null
    return url
}

private fun publicFetchUrls(input: JsonObject, row: JsonObject): Pair<HttpUrl, HttpUrl>? {
    if (input.keys.any { it !in setOf("url", "method", "response_format") }) return null
    if (input["method"] != null && input.string("method")?.uppercase(Locale.ROOT) != "GET") return null
    if ((row["status"] as? JsonPrimitive)?.intOrNull !in 200..299) return null
    if (row["notice"] != null || row.string("body").isNullOrBlank()) return null
    val requested = safePublicUrl(input.string("url")) ?: return null
    val final = safePublicUrl(row.string("final_url")) ?: return null
    return requested to final
}

private fun structuredResearchRows(raw: String?, allowJson: Boolean): JsonArray? {
    val content = raw?.trimStart()?.takeIf { it.isNotEmpty() } ?: return null
    return runCatching {
        when {
            allowJson && content.startsWith("[") -> Json.parseToJsonElement(content) as? JsonArray
            content.startsWith("<?xml") || content.startsWith("<rss") ->
                content.byteInputStream(Charsets.UTF_8).use { parseWebSearchRss(it, maxResults = 32) }
            else -> null
        }
    }.getOrNull()
}

private fun sourceIdentity(url: HttpUrl): String = url.newBuilder().fragment(null).apply {
    if (isGoogleNewsArticle(url)) query(null)
    for (name in url.queryParameterNames) {
        val key = name.lowercase(Locale.ROOT)
        if (key.startsWith("utm_") || key in trackingFields) removeAllQueryParameters(name)
    }
}.build().toString()
