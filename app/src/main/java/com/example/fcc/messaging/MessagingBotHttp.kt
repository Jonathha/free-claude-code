package com.example.fcc.messaging

import com.example.fcc.model.FccConfig
import com.example.fcc.proxy.WireTranslators
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URI
import java.util.concurrent.TimeUnit

internal fun transcribeTelegramAudio(client: OkHttpClient, token: String, fileId: String, cfg: FccConfig): String? {
    val nimKey = cfg.apiKeysFor("nvidia_nim").firstOrNull() ?: return null
    return runCatching {
        val infoReq = Request.Builder().url("https://api.telegram.org/bot$token/getFile?file_id=$fileId").get().build()
        val filePath = client.newCall(infoReq).execute().use { r ->
            val obj = WireTranslators.parseObject(r.body?.string().orEmpty())
            (obj["result"] as? JsonObject)?.get("file_path")?.jsonPrimitiveOrNull()?.contentOrNull
        } ?: return null

        val dlReq = Request.Builder().url("https://api.telegram.org/file/bot$token/$filePath").get().build()
        val audioBytes = client.newCall(dlReq).execute().use { it.body?.bytes() } ?: return null

        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("model", cfg.whisperModel)
            .addFormDataPart("file", "voice.ogg", audioBytes.toRequestBody("audio/ogg".toMediaType()))
            .build()
        val sttReq = Request.Builder()
            .url("https://integrate.api.nvidia.com/v1/audio/transcriptions")
            .header("Authorization", "Bearer $nimKey")
            .post(multipart)
            .build()
        client.newCall(sttReq).execute().use { r ->
            if (!r.isSuccessful) return null
            WireTranslators.parseObject(r.body?.string().orEmpty())["text"]?.jsonPrimitiveOrNull()?.contentOrNull
        }
    }.getOrNull()
}

internal fun sendTelegramMessage(client: OkHttpClient, token: String, chatId: String, text: String) {
    val payload = buildJsonObject {
        put("chat_id", chatId)
        put("text", text)
    }
    val req = Request.Builder()
        .url("https://api.telegram.org/bot$token/sendMessage")
        .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()
    runCatching { client.newCall(req).execute().close() }
}

internal fun buildHttpClient(proxyUrl: String): OkHttpClient {
    val builder = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
    if (proxyUrl.isNotBlank()) {
        runCatching {
            val uri = URI(proxyUrl.trim())
            if (!uri.host.isNullOrBlank() && uri.port > 0) {
                val type = if (uri.scheme?.startsWith("socks") == true) Proxy.Type.SOCKS else Proxy.Type.HTTP
                builder.proxy(Proxy(type, InetSocketAddress(uri.host, uri.port)))
            }
        }
    }
    return builder.build()
}
