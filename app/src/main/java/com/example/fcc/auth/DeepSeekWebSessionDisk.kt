package com.example.fcc.auth

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException

/** Persiste as associações entre histórico local e chats remotos no armazenamento privado. */
internal class DeepSeekWebSessionDisk(private val file: File) {
    fun load(maxEntries: Int): List<Pair<String, DeepSeekWebChatSessions.Entry>> {
        if (!file.isFile || file.length() > 2_000_000L) return emptyList()
        return runCatching {
            DataInputStream(BufferedInputStream(file.inputStream())).use { input ->
                if (input.readInt() != MAGIC) return@use emptyList()
                val count = input.readInt()
                if (count !in 0..maxEntries) return@use emptyList()
                List(count) {
                    val key = input.readUTF()
                    val chat = input.readUTF()
                    val model = input.readUTF()
                    val account = input.readUTF()
                    key to DeepSeekWebChatSessions.Entry(chat, model, account)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(entries: Map<String, DeepSeekWebChatSessions.Entry>): Boolean =
        runCatching {
            file.parentFile?.mkdirs()
            val temporary = File(file.parentFile, "${file.name}.tmp")
            DataOutputStream(BufferedOutputStream(temporary.outputStream())).use { output ->
                output.writeInt(MAGIC)
                output.writeInt(entries.size)
                entries.forEach { (key, entry) ->
                    output.writeUTF(key)
                    output.writeUTF(entry.chatId)
                    output.writeUTF(entry.modelId)
                    output.writeUTF(entry.accountKey)
                }
            }
            if (!temporary.renameTo(file)) {
                temporary.delete()
                throw IOException("Falha ao persistir as sessões do DeepSeek.")
            }
        }.isSuccess

    private companion object {
        const val MAGIC = 0x44534331
    }
}
