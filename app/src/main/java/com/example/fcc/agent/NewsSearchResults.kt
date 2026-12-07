package com.example.fcc.agent

import kotlinx.serialization.json.*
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
    // Keep a few direct publisher results, then supplement with the broader search.
    val direct = directFirst.filter { it.field("link_kind") != "aggregator" }
        .sortedByDescending { parseNewsPublishedAt(it.field("published_at")) }.take(limit / 2)
    val others = directFirst.filterNot { it in direct }
        .sortedByDescending { parseNewsPublishedAt(it.field("published_at")) }
    return (direct + others).take(limit)
        .sortedByDescending { parseNewsPublishedAt(it.field("published_at")) }
}
