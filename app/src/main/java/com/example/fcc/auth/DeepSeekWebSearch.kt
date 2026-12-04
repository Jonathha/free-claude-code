package com.example.fcc.auth

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.net.URI

/** Preserva metadados de pesquisas transmitidos pelo site sem inventar fontes. */
internal class DeepSeekWebSearch {
    private val sources = linkedMapOf<String, String>()
    private var searched = false

    fun capture(path: String?, value: JsonElement?) {
        val name = path.orEmpty().lowercase()
        if (listOf("search", "citation", "source", "reference", "web_fetch").none { it in name }) return
        searched = true
        collect(value, 0)
    }

    private fun collect(value: JsonElement?, depth: Int) {
        if (depth > 5 || sources.size >= 8) return
        when (value) {
            is JsonArray -> value.forEach { collect(it, depth + 1) }
            is JsonObject -> {
                fun field(vararg names: String): String? = names.firstNotNullOfOrNull { key ->
                    (value[key] as? JsonPrimitive)?.contentOrNull
                }
                val url = field("url", "link", "href")
                if (url != null && url.length <= 2048) {
                    val uri = runCatching { URI(url) }.getOrNull()
                    val scheme = uri?.scheme?.lowercase()
                    if (uri != null && (scheme == "http" || scheme == "https") &&
                        !uri.host.isNullOrBlank()) {
                        val title = field("title", "name")?.take(160)
                            ?.replace("\n", " ")?.replace("\r", " ")?.trim()
                        sources.putIfAbsent(url, title.orEmpty())
                    }
                }
                value.values.forEach { if (it is JsonArray || it is JsonObject) collect(it, depth + 1) }
            }
            else -> Unit
        }
    }

    fun summary(existingText: String): String {
        if (!searched) return ""
        val fresh = sources.filterKeys { it !in existingText }
        if (fresh.isEmpty()) return "\n\n[Pesquisa na web realizada pelo DeepSeek.]"
        return "\n\nFontes da pesquisa:\n" + fresh.entries.joinToString("\n") { (url, title) ->
            if (title.isBlank()) "- $url" else "- $title — $url"
        }
    }
}
