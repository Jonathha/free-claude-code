package com.example.fcc.agent

import kotlinx.serialization.json.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request

internal fun LocalToolExecutor.executeWebSearch(args: JsonObject): ToolExecutionResult {
    val query = (args["query"] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty().trim()
    if (query.isBlank() || query.length > 600 || query.split(Regex("\\s+")).size > 75)
        return ToolExecutionResult(false, "Consulta vazia ou acima do limite de pesquisa.", stepTitle = "Pesquisa inválida")
    if (secretRedactor.redact(query) != query || LOCAL_TOOL_SECRET_PLACEHOLDER_PATTERN.containsMatchIn(query))
        return ToolExecutionResult(false, "Não envie credenciais em consultas públicas.", stepTitle = "Pesquisa bloqueada")
    val url = "https://api.search.brave.com/res/v1/web/search".toHttpUrl().newBuilder()
        .addQueryParameter("q", query).addQueryParameter("count", "8").build().toString()
    val auth = secretInjector.resolveHttp(url, mapOf("X-Subscription-Token" to "{{secret:BRAVE_SEARCH_API_KEY}}"), null)
    val resolved = auth.request ?: return ToolExecutionResult(false,
        auth.error.orEmpty() + " Cadastre BRAVE_SEARCH_API_KEY via request_secret para api.search.brave.com.",
        stepTitle = "Pesquisa não configurada")
    return runCatching {
        val builder = Request.Builder().url(resolved.url).header("Accept", "application/json")
        resolved.headers.forEach { (name, value) -> builder.header(name, value) }
        secretHttp.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) return@use ToolExecutionResult(false,
                "Brave Search retornou HTTP ${response.code}.", stepTitle = "Falha na pesquisa")
            val root = Json.parseToJsonElement(response.peekBody(512 * 1024L).string()) as JsonObject
            val web = root["web"] as? JsonObject
            val entries = (web?.get("results") as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
            val results = entries.take(8).mapNotNull { item ->
                val link = (item["url"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
                if (!link.startsWith("https://") && !link.startsWith("http://")) return@mapNotNull null
                buildJsonObject {
                    put("url", link)
                    put("title", (item["title"] as? JsonPrimitive)?.contentOrNull.orEmpty().take(300))
                    put("description", (item["description"] as? JsonPrimitive)?.contentOrNull.orEmpty().take(800))
                }
            }
            ToolExecutionResult(true, JsonArray(results).toString(), stepTitle = "Pesquisa concluída",
                stepDetail = "${results.size} resultado(s)")
        }
    }.getOrElse { ToolExecutionResult(false, "Falha ao consultar ou interpretar a pesquisa.",
        stepTitle = "Erro de pesquisa") }
}
