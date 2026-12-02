package com.example.fcc.proxy

import com.example.fcc.model.ProviderApiFormat
import com.example.fcc.model.ProviderCatalog
import com.example.fcc.model.ProviderDescriptor
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import okhttp3.Response

internal fun parseModelsResponse(
    resp: Response,
    desc: ProviderDescriptor?,
    providerId: String,
): List<String> {
    val bodyStr = resp.body?.string().orEmpty()
    if (!resp.isSuccessful) {
        error("HTTP ${resp.code}: ${bodyStr.take(200).ifBlank { resp.message }}")
    }
    val root = WireTranslators.parseObject(bodyStr)
    val rawList: List<String> = when {
        root["data"] is JsonArray -> root["data"]!!.let { it as JsonArray }.mapNotNull { el ->
            (el as? JsonObject)?.get("id")?.jsonPrimitiveOrNull()?.contentOrNull
        }
        root["models"] is JsonArray -> root["models"]!!.let { it as JsonArray }.mapNotNull { el ->
            val obj = el as? JsonObject
            if (obj == null) null else extractModelId(obj, desc)
        }
        else -> emptyList()
    }
    val filtered = if (providerId == "nvidia_nim") {
        rawList.filterNot { it in ProviderCatalog.nvidiaNimExclusions }
    } else {
        rawList
    }
    return filtered.distinct().sorted()
}

private fun extractModelId(obj: JsonObject, desc: ProviderDescriptor?): String? {
    if (desc?.apiFormat == ProviderApiFormat.OPENAI_CODEX) {
        val vis = obj["visibility"]?.jsonPrimitiveOrNull()?.contentOrNull
        if (vis != null && vis != "list") return null
        return obj["slug"]?.jsonPrimitiveOrNull()?.contentOrNull
            ?: obj["id"]?.jsonPrimitiveOrNull()?.contentOrNull
    }
    val methods = (obj["supportedGenerationMethods"] as? JsonArray)
        ?.mapNotNull { it.jsonPrimitiveOrNull()?.contentOrNull }
    if (methods != null && "generateContent" !in methods) return null
    return obj["name"]?.jsonPrimitiveOrNull()?.contentOrNull?.removePrefix("models/")
        ?: obj["model"]?.jsonPrimitiveOrNull()?.contentOrNull
        ?: obj["id"]?.jsonPrimitiveOrNull()?.contentOrNull
}
