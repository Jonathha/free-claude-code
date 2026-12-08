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
        if (!result.ok || toolName !in setOf("web_search", "fetch_url")) return result
        val payload = runCatching { Json.parseToJsonElement(result.output) }.getOrNull() ?: return result
        val annotated = when {
            toolName == "web_search" && payload is JsonArray -> JsonArray(payload.map { row ->
                if (row !is JsonObject) row else withSourceId(row, searchSource(row))
            })
            toolName == "fetch_url" && payload is JsonObject ->
                withSourceId(payload, fetchSource(input, payload))
            else -> return result
        }
        return if (annotated == payload) result else result.copy(output = annotated.toString())
    }

    private fun searchSource(row: JsonObject): String? {
        if (row.string("link_kind") == "aggregator") return null
        val url = publicSourceUrl(row.string("url")) ?: return null
        val title = publicationTitle(row.string("title")) ?: return null
        return register(url, row.string("url") ?: return null, title, row, fetch = false)
    }

    private fun fetchSource(input: JsonObject, row: JsonObject): String? {
        if (input.keys.any { it !in setOf("url", "method", "response_format") }) return null
        if (input["method"] != null && input.string("method")?.uppercase(Locale.ROOT) != "GET") return null
        if ((row["status"] as? JsonPrimitive)?.intOrNull !in 200..299) return null
        if (row["notice"] != null || row.string("body").isNullOrBlank()) return null
        val requested = publicSourceUrl(input.string("url")) ?: return null
        val raw = row.string("final_url") ?: return null
        val url = publicSourceUrl(raw) ?: return null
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
        val siteName = row.string("source").clean(120) ?: current?.takeIf {
            publicSourceUrl(it.url)?.host?.removePrefix("www.") == domain
        }?.siteName ?: domain
        val logo = row.string("logo_url")?.let { value ->
            value.toHttpUrlOrNull()?.takeIf {
                it.isHttps && it.username.isEmpty() && it.password.isEmpty() &&
                    it.host.removePrefix("www.") == domain && !value.isRedacted()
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

private fun publicSourceUrl(raw: String?): HttpUrl? {
    if (raw == null || raw.length > 4096 || raw.isRedacted()) return null
    val url = raw.toHttpUrlOrNull() ?: return null
    val host = url.host
    if (url.username.isNotEmpty() || url.password.isNotEmpty() || isNewsAggregatorLink(url) ||
        host in setOf("t.co", "bit.ly", "tinyurl.com", "localhost") ||
        host.endsWith(".local") || host.endsWith(".localhost") || '.' !in host ||
        host.all { it.isDigit() || it == '.' } ||
        url.queryParameterNames.any { it.lowercase(Locale.ROOT) in unsafeQueryFields }) return null
    val path = url.encodedPath
    if ((path == "/" && url.queryParameterNames.none { it in setOf("p", "id", "article", "story") }) ||
        sourceAssetSuffix.containsMatchIn(path) || sourceNavigation.containsMatchIn(path)) return null
    return url
}

private fun sourceIdentity(url: HttpUrl): String = url.newBuilder().fragment(null).apply {
    for (name in url.queryParameterNames) {
        val key = name.lowercase(Locale.ROOT)
        if (key.startsWith("utm_") || key in trackingFields) removeAllQueryParameters(name)
    }
}.build().toString()
