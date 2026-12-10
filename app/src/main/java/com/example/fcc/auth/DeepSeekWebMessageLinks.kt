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

    private fun observedFile(scope: String, modelId: String, accountKey: String): AtomicFile {
        require(UUID.fromString(scope).toString() == scope)
        val key = DeepSeekWebFingerprint.sha256Hex("$scope:$modelId:$accountKey")
        return AtomicFile(File(root, "observed/$key.bin"))
    }

    @Synchronized
    fun observed(scope: String, modelId: String, accountKey: String): DeepSeekObservedSubmission? {
        val atomic = observedFile(scope, modelId, accountKey)
        if (!atomic.baseFile.exists() && !File(atomic.baseFile.path + ".bak").exists() &&
            !File(atomic.baseFile.path + ".new").exists()) return null
        return DataInputStream(atomic.openRead()).use { input ->
            require(input.readInt() == 1)
            DeepSeekObservedSubmission(input.readUTF(), input.readUTF(),
                input.readUTF().ifEmpty { null }, input.readUTF(), input.readBoolean())
        }
    }

    @Synchronized
    fun saveObserved(scope: String, modelId: String, accountKey: String, record: DeepSeekObservedSubmission): Boolean = runCatching {
        val atomic = observedFile(scope, modelId, accountKey)
        atomic.baseFile.parentFile?.mkdirs()
        val output = atomic.startWrite()
        try {
            DataOutputStream(output).apply {
                writeInt(1)
                writeUTF(record.requestKey)
                writeUTF(record.systemKey)
                writeUTF(record.chatId.orEmpty())
                writeUTF(record.promptHash)
                writeBoolean(record.fullPrompt)
                flush()
            }
            atomic.finishWrite(output)
        } catch (error: Exception) {
            atomic.failWrite(output)
            throw error
        }
    }.isSuccess

    @Synchronized
    fun clearObserved(scope: String, modelId: String, accountKey: String, requestKey: String) {
        if (observed(scope, modelId, accountKey)?.requestKey == requestKey)
            observedFile(scope, modelId, accountKey).delete()
    }

    fun find(run: DeepSeekWebLocalRun): DeepSeekWebMessageLink? = find(run.conversationId, run.messageId)

    fun find(conversationId: String, messageId: String): DeepSeekWebMessageLink? = runCatching {
        DataInputStream(AtomicFile(file(conversationId, messageId)).openRead()).use { input ->
            require(input.readInt() == 1)
            DeepSeekWebMessageLink(
                input.readUTF(), input.readUTF(), input.readUTF(), input.readUTF(),
                input.readUTF(), input.readBoolean(), input.readInt(),
            )
        }
    }.getOrNull()

    fun save(run: DeepSeekWebLocalRun, link: DeepSeekWebMessageLink): Boolean = save(run.conversationId, run.messageId, link)

    fun save(conversationId: String, messageId: String, link: DeepSeekWebMessageLink): Boolean = runCatching {
        val target = file(conversationId, messageId)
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
