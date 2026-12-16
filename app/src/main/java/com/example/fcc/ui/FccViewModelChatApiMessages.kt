package com.example.fcc.ui

import android.app.Application
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

open class FccViewModelChatApiMessages(application: Application) : FccViewModelChatFailure(application) {

    internal fun buildApiMessageJson(msg: ChatUiMessage, preloadedBase64: String?): JsonObject {
        val imgPath = msg.imagePath
        if (msg.role == "user" && !imgPath.isNullOrBlank()) {
            val b64 = preloadedBase64 ?: runtime.chatHistoryStore.readImageBase64(imgPath)
            if (!b64.isNullOrBlank()) {
                val mime = msg.imageMimeType ?: "image/jpeg"
                val text = msg.text.ifBlank { "Descreva ou analise esta imagem." }
                return buildJsonObject {
                    put("role", "user")
                    put("content", buildJsonArray {
                        add(buildJsonObject {
                            put("type", "image")
                            put("source", buildJsonObject {
                                put("type", "base64")
                                put("media_type", mime)
                                put("data", b64)
                            })
                        })
                        add(buildJsonObject {
                            put("type", "text")
                            put("text", text)
                        })
                    })
                }
            }
        }
        return buildJsonObject {
            put("role", msg.role)
            put("content", msg.text)
        }
    }
}
