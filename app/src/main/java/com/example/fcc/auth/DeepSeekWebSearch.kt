package com.example.fcc.auth

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import java.net.URI

/** Metadados de pesquisa do DeepSeek Web, separados do texto da resposta. */
internal class DeepSeekWebSearch {
    data class Source(val url: String, val title: String)
    data class Snapshot(
        val enabled: Boolean?,
        val triggered: Boolean?,
        val status: String?,
        val sources: List<Source>,
    )

    private val sources = linkedMapOf<String, String>()
    private var enabled: Boolean? = null
    private var triggered: Boolean? = null
    private var status: String? = null

    fun capture(path: String?, value: JsonElement?) {
        val name = path.orEmpty().lowercase()
        if (name.isEmpty() || name == "response") {
            val obj = value as? JsonObject ?: return
            val response = obj["response"] as? JsonObject ?: obj
            for (field in listOf("search_enabled", "search_triggered", "search_status", "search_results", "references")) {
                response[field]?.let { capture("response/$field", it) }
            }
            return
        }

        when {
            name.endsWith("search_enabled") ->
                enabled = (value as? JsonPrimitive)?.booleanOrNull
            name.endsWith("search_triggered") ->
                triggered = (value as? JsonPrimitive)?.booleanOrNull
            name.endsWith("search_status") ->
                status = (value as? JsonPrimitive)?.contentOrNull
            listOf("search_results", "source", "citation", "reference", "web_fetch").any { it in name } ->
                collectSources(value, 0)
        }
    }

    private fun collectSources(value: JsonElement?, depth: Int) {
        if (depth > 6 || sources.size >= 32) return
        when (value) {
            is JsonArray -> value.forEach { collectSources(it, depth + 1) }
            is JsonObject -> {
                fun field(vararg keys: String): String? = keys.firstNotNullOfOrNull { key ->
                    (value[key] as? JsonPrimitive)?.contentOrNull
                }
                val url = field("url", "link", "href")
                if (url != null && url.length <= 2048) {
                    val uri = runCatching { URI(url) }.getOrNull()
                    val scheme = uri?.scheme?.lowercase()
                    if ((scheme == "http" || scheme == "https") && !uri?.host.isNullOrBlank()) {
                        val title = field("title", "name").orEmpty().take(160)
                            .replace("\n", " ").replace("\r", " ").trim()
                        sources.putIfAbsent(url, title)
                    }
                }
                value.values.forEach {
                    if (it is JsonArray || it is JsonObject) collectSources(it, depth + 1)
                }
            }
            else -> Unit
        }
    }

    /** Leitura independente; nunca transforma resultados de pesquisa em texto do chat. */
    fun snapshot(): Snapshot = Snapshot(
        enabled = enabled,
        triggered = triggered,
        status = status,
        sources = sources.map { (url, title) -> Source(url, title) },
    )
}
