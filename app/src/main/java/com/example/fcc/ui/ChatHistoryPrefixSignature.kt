package com.example.fcc.ui

import java.nio.ByteBuffer
import java.security.MessageDigest

internal fun chatHistoryPrefixSignature(messages: List<ChatUiMessage>): String {
    val digest = MessageDigest.getInstance("SHA-256")
    fun add(value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        digest.update(ByteBuffer.allocate(4).putInt(bytes.size).array())
        digest.update(bytes)
    }
    for (msg in messages) {
        add(msg.id)
        add(msg.role)
        add(msg.text)
        add(msg.imagePath.orEmpty())
        add(msg.imageMimeType.orEmpty())
        add(msg.isError.toString())
        msg.editScope?.let { add("editScope:$it") }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}
