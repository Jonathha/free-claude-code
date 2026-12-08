package com.example.fcc.agent

import kotlinx.serialization.json.*
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

private fun JsonObject.field(name: String) = (get(name) as? JsonPrimitive)?.contentOrNull.orEmpty()

internal fun parseNewsPublishedAt(raw: String): Long? {
    val value = raw.trim()
    for (pattern in listOf("EEE, dd MMM yyyy HH:mm:ss Z", "EEE, dd MMM yyyy HH:mm:ss z",
        "dd MMM yyyy HH:mm:ss Z", "yyyy-MM-dd'T'HH:mm:ss.SSSXXX", "yyyy-MM-dd'T'HH:mm:ssXXX")) {
        val format = SimpleDateFormat(pattern, Locale.US).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val pos = ParsePosition(0)
        val parsed = format.parse(value, pos)
        if (parsed != null && pos.index == value.length) return parsed.time
    }
    return null
}

internal fun recentNewsItems(items: List<JsonObject>, now: Long, days: Int, query: String): List<JsonObject> {
    val cutoff = now - days * 86_400_000L
    val terms = query.lowercase(Locale.ROOT).split(Regex("[^\\p{L}\\p{N}]+"))
        .filter { it.length >= 2 && it !in setOf("de", "da", "do", "das", "dos", "em", "no", "na", "e", "a", "o") }
    return items.filter { item ->
        val date = parseNewsPublishedAt(item.field("published_at"))
        val text = (item.field("title") + " " + item.field("description")).lowercase(Locale.ROOT)
        item.field("title").isNotBlank() && item.field("url").isNotBlank() &&
            date != null && date in cutoff..now &&
            (query.isBlank() || (terms.isNotEmpty() && terms.all { it in text }))
    }
}

internal fun selectNewsItems(items: List<JsonObject>, limit: Int = 12): List<JsonObject> {
    fun titleKey(item: JsonObject): String {
        val title = item.field("title")
        val source = item.field("source")
        return (if (source.isNotBlank()) title.removeSuffix(" - $source") else title)
            .trim().lowercase(Locale.ROOT)
    }
    val directFirst = items.sortedBy { it.field("link_kind") == "aggregator" }
        .distinctBy { it.field("url") }.distinctBy(::titleKey)
    if (limit <= 0) return emptyList()
    fun sourceName(item: JsonObject): String = item.field("source").trim().lowercase(Locale.ROOT)
    fun publisherHost(item: JsonObject): String? {
        val url = (if (item.field("link_kind") == "aggregator") item.field("source_url") else item.field("url"))
            .toHttpUrlOrNull() ?: return null
        return if (isNewsAggregatorLink(url)) null else url.host.removePrefix("www.").removePrefix("m.")
    }
    val hostsByName = directFirst.mapNotNull { item ->
        val name = sourceName(item)
        if (name.isBlank()) null else publisherHost(item)?.let { name to it }
    }.groupBy({ it.first }, { it.second }).mapValues { (_, hosts) -> hosts.distinct().singleOrNull() }
    fun publisher(item: JsonObject): String? {
        val name = sourceName(item)
        val host = publisherHost(item) ?: hostsByName[name]
        return if (host != null) "host:$host" else name.takeIf { it.isNotBlank() }?.let { "name:$it" }
    }

    val ranked = directFirst.sortedByDescending { parseNewsPublishedAt(it.field("published_at")) }
        .map { item -> item to publisher(item) }
    val counts = mutableMapOf<String, Int>()
    val selected = linkedSetOf<JsonObject>()
    fun add(item: JsonObject, key: String) {
        if (selected.add(item)) counts[key] = (counts[key] ?: 0) + 1
    }

    // Reserve a few direct links, but don't spend those slots on the same publisher.
    for ((item, key) in ranked) {
        if (selected.size >= limit / 2) break
        if (item.field("link_kind") != "aggregator" && key != null && key !in counts) add(item, key)
    }
    // Give other identified publishers a slot before repeating any of them.
    for (perPublisher in 1..2) {
        for ((item, key) in ranked) {
            if (selected.size >= limit) break
            if (key != null && (counts[key] ?: 0) < perPublisher) add(item, key)
        }
    }
    // Diversity is a preference, not a reason to leave useful slots empty.
    for ((item, _) in ranked) {
        if (selected.size >= limit) break
        selected.add(item)
    }
    return selected.sortedByDescending { parseNewsPublishedAt(it.field("published_at")) }
}
