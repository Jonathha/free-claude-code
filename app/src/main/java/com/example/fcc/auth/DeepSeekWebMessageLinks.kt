package com.example.fcc.auth

import android.util.AtomicFile
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.UUID

internal class DeepSeekWebMessageLinks(private val root: File) {
    private fun file(conversationId: String, messageId: String): File {
        require(UUID.fromString(conversationId).toString() == conversationId)
        require(UUID.fromString(messageId).toString() == messageId)
        return File(File(root, conversationId), "$messageId.bin")
    }

    fun find(run: DeepSeekWebLocalRun): DeepSeekWebMessageLink? = runCatching {
        DataInputStream(AtomicFile(file(run.conversationId, run.messageId)).openRead()).use { input ->
            require(input.readInt() == 1)
            DeepSeekWebMessageLink(
                input.readUTF(), input.readUTF(), input.readUTF(), input.readUTF(),
                input.readUTF(), input.readBoolean(), input.readInt(),
            )
        }
    }.getOrNull()

    fun save(run: DeepSeekWebLocalRun, link: DeepSeekWebMessageLink): Boolean = runCatching {
        val target = file(run.conversationId, run.messageId)
        target.parentFile?.mkdirs()
        val atomic = AtomicFile(target)
        val output = atomic.startWrite()
        try {
            DataOutputStream(output).apply {
                writeInt(1)
                writeUTF(link.chatId)
                writeUTF(link.modelId)
                writeUTF(link.accountKey)
                writeUTF(link.promptHash)
                writeUTF(link.userTextHash)
                writeBoolean(link.fullPrompt)
                writeInt(link.freshCount)
                flush()
            }
            atomic.finishWrite(output)
        } catch (e: Exception) {
            atomic.failWrite(output)
            throw e
        }
    }.isSuccess
}
