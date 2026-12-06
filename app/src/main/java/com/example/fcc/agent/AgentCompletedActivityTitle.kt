package com.example.fcc.agent

import kotlinx.serialization.json.*
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal fun completedActivityTitle(call: ParsedToolCall, step: AgentStepRecord, result: ToolExecutionResult): String {
    if (!result.ok) return result.stepTitle
    val method = (call.input["method"] as? JsonPrimitive)?.contentOrNull?.uppercase()
    return when {
        call.name == "web_search" -> "Buscou na web"
        call.name == "fetch_url" && method in listOf(null, "GET", "HEAD") -> {
            val url = runCatching {
                (Json.parseToJsonElement(result.output) as? JsonObject)?.get("final_url") as? JsonPrimitive
            }.getOrNull()?.contentOrNull?.toHttpUrlOrNull()
            // The pending title is already redacted; never add a raw URL to the summary.
            val host = url?.host
            if (host != null && host in step.detail) "Leu $host" else result.stepTitle
        }
        call.name == "list_directory" && step.detail.isNotBlank() ->
            "Listou ${step.detail.take(100)}"
        call.name == "search_files" && step.detail.isNotBlank() ->
            "Buscou por ${step.detail.take(100)}"
        else -> result.stepTitle
    }
}
