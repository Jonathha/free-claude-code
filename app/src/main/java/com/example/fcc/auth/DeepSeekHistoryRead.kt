package com.example.fcc.auth

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Read the already-connected user's conversation. No writes or retries on access denial. */
internal fun WebAccountAuthManager.readDeepSeekHistory(
    chatId: String, token: String,
): List<DeepSeekHistoryMessage>? = readDeepSeekHistory(http, chatId, token)

internal fun readDeepSeekHistory(
    http: OkHttpClient, chatId: String, token: String,
): List<DeepSeekHistoryMessage>? = runCatching {
    if (token.isBlank() || !chatId.matches(Regex("[A-Za-z0-9_-]{1,128}"))) return null
    val url = (WebAccountAuthManager.DEEPSEEK_WEB_URL + "api/v0/chat/history_messages").toHttpUrl()
        .newBuilder().addQueryParameter("chat_session_id", chatId)
        .addQueryParameter("cache_version", "0").build()
    val request = Request.Builder().url(url)
        .header("Authorization", "Bearer " + token)
        .header("Accept", "application/json")
        .header("Cache-Control", "no-cache")
        .get().build()
    val reader = http.newBuilder().followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false).callTimeout(10, TimeUnit.SECONDS).build()
    reader.newCall(request).execute().use { response ->
        if (!response.isSuccessful) return null
        val maxBytes = 4L * 1024 * 1024
        val body = response.peekBody(maxBytes + 1).bytes()
        if (body.size.toLong() > maxBytes) return null
        parseDeepSeekHistory(body.toString(Charsets.UTF_8), chatId)
    }
}.getOrNull()
