package com.example.fcc.auth

import com.example.fcc.proxy.WireTranslators
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

internal fun fetchCodexModels(http: OkHttpClient, accessToken: String, accountId: String): List<String> {
        return runCatching {
            val req = Request.Builder()
                .url("https://chatgpt.com/backend-api/codex/models?client_version=1.0.0")
                .header("Authorization", "Bearer $accessToken")
                .header("ChatGPT-Account-ID", accountId)
                .header("originator", WebAccountAuthManager.OPENAI_CODEX_ORIGINATOR)
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val root = WireTranslators.parseObject(resp.body?.string().orEmpty())
                val arr = root["models"] as? JsonArray ?: return emptyList()
                arr.mapNotNull { el ->
                    val o = el as? JsonObject ?: return@mapNotNull null
                    if (o["visibility"]?.jsonPrimitiveOrNull()?.contentOrNull != "list") return@mapNotNull null
                    o["slug"]?.jsonPrimitiveOrNull()?.contentOrNull
                }.distinct()
            }
        }.getOrDefault(emptyList())
}
