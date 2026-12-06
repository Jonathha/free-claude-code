package com.example.fcc

import com.example.fcc.auth.DeepSeekWebChatSessions
import com.example.fcc.auth.DeepSeekWebFingerprint
import com.example.fcc.auth.DeepSeekWebSessionDisk
import java.io.DataOutputStream
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DeepSeekSessionPersistenceTest {
    private fun u(text: String) = "user" to text
    private fun a(text: String) = "assistant" to text

    @Test fun remoteChatSurvivesRestartAndRetryWithoutNewConversation() {
        val folder = Files.createTempDirectory("deepseek-session-test").toFile()
        try {
            val file = File(folder, "sessions.bin")
            val history = listOf(u("Eae"))
            val next = history + listOf(a("Oi"), u("Mais sobre IA"))
            val key = DeepSeekWebFingerprint.chain("agent", history).last()
            val first = DeepSeekWebChatSessions(disk = DeepSeekWebSessionDisk(file))
            assertEquals(true, first.put(key, DeepSeekWebChatSessions.Entry("chat-original", "model", "account", investigationSeen = true, customizationApplied = true)))

            val reopened = DeepSeekWebChatSessions(disk = DeepSeekWebSessionDisk(file))
            val hashes = DeepSeekWebFingerprint.chain("agent", next)
            val found = reopened.find(hashes, next, "model", "account")
            assertNotNull(found)
            assertEquals("chat-original", found!!.chatId)
            assertEquals(true, found.investigationSeen)
            assertEquals(true, found.customizationApplied)
            assertEquals(listOf(u("Mais sobre IA")), found.newTurns)
            assertEquals(1, reopened.size())
            assertEquals("chat-original", reopened.find(hashes, next, "model", "account")!!.chatId)
            assertNull(reopened.find(hashes, next, "model", "other-account"))
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test fun legacySessionsAreRestoredWithoutAssumingInstructionsWereSent() {
        val file = Files.createTempFile("deepseek-legacy-session", ".bin").toFile()
        try {
            DataOutputStream(file.outputStream()).use { output ->
                output.writeInt(0x44534331)
                output.writeInt(1)
                listOf("key", "chat", "model", "account").forEach(output::writeUTF)
            }
            val entry = DeepSeekWebChatSessions(disk = DeepSeekWebSessionDisk(file))
                .exact("key", "model", "account")
            assertNotNull(entry)
            assertEquals(false, entry!!.investigationSeen)
            assertEquals(false, entry.customizationApplied)
        } finally {
            file.delete()
        }
    }

    @Test fun corruptedFileDoesNotAssociateWrongChat() {
        val folder = Files.createTempDirectory("deepseek-corrupt-test").toFile()
        try {
            val file = File(folder, "sessions.bin")
            file.writeText("invalid")
            val restored = DeepSeekWebChatSessions(disk = DeepSeekWebSessionDisk(file))
            assertEquals(0, restored.size())
        } finally {
            folder.deleteRecursively()
        }
    }
}
