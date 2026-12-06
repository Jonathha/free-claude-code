package com.example.fcc.ui.components

import com.example.fcc.agent.AgentStepRecord
import com.example.fcc.agent.AgentStepStatus
import kotlinx.serialization.json.*
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal data class AgentWebSource(val title: String, val url: String, val host: String)
internal data class AgentWebActivity(val request: String, val sources: List<AgentWebSource>, val isSearch: Boolean)

internal fun agentWebActivity(step: AgentStepRecord, request: String, result: String): AgentWebActivity? {
    if (step.status != AgentStepStatus.DONE || step.toolName !in setOf("web_search", "fetch_url")) return null
    return runCatching {
        val req = Json.parseToJsonElement(request).jsonObject
        fun source(raw: String, title: String): AgentWebSource? {
            if (raw.contains("[REDACTED]") || raw.contains("{{secret:", ignoreCase = true)) return null
            val url = raw.toHttpUrlOrNull() ?: return null
            if (url.username.isNotBlank() || url.password.isNotBlank()) return null
            return AgentWebSource(title.ifBlank { url.host }, url.toString(), url.host)
        }
        if (step.toolName == "web_search") {
            val query = req["query"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val results = Json.parseToJsonElement(result).jsonArray.mapNotNull {
                val obj = it as? JsonObject ?: return@mapNotNull null
                source(obj["url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty())
            }
            AgentWebActivity(query, results, true)
        } else {
            if (req["method"]?.jsonPrimitive?.contentOrNull?.uppercase() !in listOf(null, "GET", "HEAD") ||
                req["headers"] != null || req["body"] != null) return null
            val original = req["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val res = Json.parseToJsonElement(result).jsonObject
            if (res["status"]?.jsonPrimitive?.intOrNull !in 200..299) return null
            val link = source(res["final_url"]?.jsonPrimitive?.contentOrNull.orEmpty(), "") ?: return null
            if (source(original, "") == null) return null
            AgentWebActivity(original, listOf(link), false)
        }
    }.getOrNull()
}
