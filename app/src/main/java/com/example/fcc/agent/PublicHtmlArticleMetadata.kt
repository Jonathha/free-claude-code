package com.example.fcc.agent

import kotlinx.serialization.json.*
import org.jsoup.nodes.Document

internal fun articleJsonLdPublishedAt(doc: Document): String? {
    val dates = linkedSetOf<String>()
    val types = setOf("Article", "NewsArticle", "BlogPosting", "ReportageNewsArticle", "AnalysisNewsArticle")
    var visited = 0
    fun visit(value: JsonElement, depth: Int) {
        if (depth > 8 || visited++ >= 512) return
        when (value) {
            is JsonArray -> value.forEach { visit(it, depth + 1) }
            is JsonObject -> {
                val type = value["@type"]
                val names = if (type is JsonArray) type.filterIsInstance<JsonPrimitive>().map { it.content }
                    else listOfNotNull((type as? JsonPrimitive)?.contentOrNull)
                if (names.any { it in types }) {
                    (value["datePublished"] as? JsonPrimitive)?.takeIf { it.isString }?.content
                        ?.trim()?.takeIf { it.isNotBlank() && it.length <= 160 }?.let(dates::add)
                }
                value["@graph"]?.let { visit(it, depth + 1) }
                value["mainEntity"]?.let { visit(it, depth + 1) }
            }
            else -> Unit
        }
    }
    for (script in doc.select("script[type=application/ld+json]").take(16)) {
        val raw = script.data()
        if (raw.length > 64_000) continue
        val parsed = runCatching { Json.parseToJsonElement(raw) }.getOrNull() ?: continue
        visit(parsed, 0)
    }
    return dates.singleOrNull()
}
