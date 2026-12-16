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
        if (!file.isFile || file.length() > 5_000_000L) return emptyList()
        return runCatching {
            DataInputStream(BufferedInputStream(file.inputStream())).use { input ->
                val magic = input.readInt()
                if (magic != MAGIC && magic != HASHES_MAGIC && magic != EFFORT_MAGIC && magic != PREVIOUS_MAGIC && magic != LEGACY_MAGIC) return@use emptyList()
                val count = input.readInt()
                if (count !in 0..maxEntries) return@use emptyList()
                List(count) {
                    val key = input.readUTF()
                    val chat = input.readUTF()
                    val model = input.readUTF()
                    val account = input.readUTF()
                    val investigationSeen = magic != LEGACY_MAGIC && input.readBoolean()
                    val customizationApplied = magic != LEGACY_MAGIC && input.readBoolean()
                    val effortGuideSeen = (magic == MAGIC || magic == HASHES_MAGIC || magic == EFFORT_MAGIC) && input.readBoolean()
                    val instructionHashes = if (magic == MAGIC || magic == HASHES_MAGIC) {
                        val size = input.readInt()
                        check(size in 0..MAX_INSTRUCTION_HASHES)
                        buildMap {
                            repeat(size) {
                                val name = input.readUTF()
                                val hash = input.readUTF()
                                check(name.length in 1..100 && INSTRUCTION_HASH.matches(hash))
                                put(name, hash)
                            }
                        }
                    } else emptyMap()
                    val systemKey = if (magic == MAGIC) input.readUTF().ifEmpty { null } else null
                    val confirmedKey = if (magic == MAGIC) input.readUTF().ifEmpty { null } else null
                    key to DeepSeekWebChatSessions.Entry(chat, model, account, investigationSeen, customizationApplied, effortGuideSeen, instructionHashes, systemKey, confirmedKey)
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
                    output.writeBoolean(entry.investigationSeen)
                    output.writeBoolean(entry.customizationApplied)
                    output.writeBoolean(entry.effortGuideSeen)
                    check(entry.instructionHashes.size <= MAX_INSTRUCTION_HASHES)
                    output.writeInt(entry.instructionHashes.size)
                    entry.instructionHashes.forEach { (name, hash) ->
                        output.writeUTF(name)
                        output.writeUTF(hash)
                    }
                    output.writeUTF(entry.systemKey.orEmpty())
                    output.writeUTF(entry.confirmedKey.orEmpty())
                }
            }
            if (!temporary.renameTo(file)) {
                temporary.delete()
                throw IOException("Falha ao persistir as sessões do DeepSeek.")
            }
        }.isSuccess

    private companion object {
        const val LEGACY_MAGIC = 0x44534331
        const val PREVIOUS_MAGIC = 0x44534332
        const val EFFORT_MAGIC = 0x44534333
        const val HASHES_MAGIC = 0x44534335
        const val MAGIC = 0x44534336
        const val MAX_INSTRUCTION_HASHES = 12
        val INSTRUCTION_HASH = Regex("[0-9a-f]{64}")
    }
}
