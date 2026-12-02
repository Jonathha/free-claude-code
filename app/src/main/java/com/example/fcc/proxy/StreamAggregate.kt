package com.example.fcc.proxy

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okio.BufferedSource

internal fun aggregateStreamText(source: BufferedSource): StringBuilder {
    val fullText = StringBuilder()
    while (!source.exhausted()) {
        val line = source.readUtf8Line() ?: break
        if (!line.startsWith("data:")) continue
        val data = line.removePrefix("data:").trim()
        if (data == "[DONE]" || data.isBlank()) continue
        runCatching {
            val obj = WireTranslators.parseObject(data)
            val deltaText = obj["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("delta")?.jsonObject?.get("content")?.jsonPrimitiveOrNull()?.contentOrNull
                ?: obj["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("content")?.jsonObject?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("text")?.jsonPrimitiveOrNull()?.contentOrNull
            if (!deltaText.isNullOrEmpty()) fullText.append(deltaText)
        }
    }
    return fullText
}
