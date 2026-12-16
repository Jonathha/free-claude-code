package com.example.fcc

import com.example.fcc.auth.DeepSeekWebChatSessions
import com.example.fcc.auth.DeepSeekWebMessageLinks
import com.example.fcc.auth.DeepSeekObservedSubmission
import com.example.fcc.auth.DeepSeekWebFingerprint
import com.example.fcc.auth.DeepSeekWebSessionDisk
import java.io.DataOutputStream
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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

    @Test fun confirmedInstructionHashesSurviveReopenAndStayBoundToPrefix() {
        val file = Files.createTempFile("deepseek-instruction-receipt", ".bin").toFile()
        try {
            val first = listOf(u("pedido"))
            val next = first + listOf(a("resposta"), u("continuar"))
            val hashes = mapOf("guia" to DeepSeekWebFingerprint.sha256Hex("instrução"))
            val key = DeepSeekWebFingerprint.chain("agent", first).last()
            val disk = DeepSeekWebSessionDisk(file)
            val sessions = DeepSeekWebChatSessions(disk = disk)
            assertEquals(true, sessions.put(key, DeepSeekWebChatSessions.Entry("chat", "model", "account", instructionHashes = hashes)))
            val reopened = DeepSeekWebChatSessions(disk = disk)
            assertEquals(hashes, reopened.find(DeepSeekWebFingerprint.chain("agent", next), next, "model", "account")?.instructionHashes)
            assertNull(reopened.find(DeepSeekWebFingerprint.chain("agent:compact:new", next), next, "model", "account"))
            assertNull(reopened.find(DeepSeekWebFingerprint.chain("agent", next), next, "model", "other-account"))
        } finally { file.delete() }
    }

    @Test fun completedMemoryFreePrefixKeepsTheSameRemoteChatAfterReopening() {
        val file = Files.createTempFile("deepseek-confirmed-prefix", ".bin").toFile()
        try {
            val scope = "scope"
            val system = "agent"
            val raw = kotlinx.serialization.json.Json.parseToJsonElement("""[
                {"role":"user","content":"pedido"},
                {"role":"assistant","content":[{"type":"tool_use","id":"mem","name":"search_memory","input":{"query":"projeto"}}]},
                {"role":"user","content":[{"type":"tool_result","tool_use_id":"mem","content":"nota privada"}]},
                {"role":"assistant","content":"resposta"}
            ]""").let { it as kotlinx.serialization.json.JsonArray }.map { it as kotlinx.serialization.json.JsonObject }
            fun turns(messages: List<kotlinx.serialization.json.JsonObject>) =
                com.example.fcc.auth.deepSeekWebTurns(kotlinx.serialization.json.JsonObject(mapOf("messages" to kotlinx.serialization.json.JsonArray(messages))))
            val requestKey = DeepSeekWebFingerprint.chain(system, turns(raw.dropLast(1))).last()
            val durable = turns(com.example.fcc.agent.withoutProjectMemoryTools(raw))
            assertEquals(listOf(u("pedido"), a("resposta")), durable)
            val completedKey = DeepSeekWebFingerprint.chain(system, durable).last()
            val entry = DeepSeekWebChatSessions.Entry("same-chat", "model", "account", systemKey = system)
            val disk = DeepSeekWebSessionDisk(file)
            val sessions = DeepSeekWebChatSessions(disk = disk)
            assertEquals(true, sessions.putConfirmed(scope, requestKey, entry))
            assertEquals(true, sessions.putConfirmed(scope, completedKey, entry))
            val restored = DeepSeekWebChatSessions(disk = disk)
            val latest = requireNotNull(restored.latest(scope, "model", "account"))
            assertEquals(completedKey, latest.confirmedKey)
            assertEquals(system, latest.systemKey)
            val next = durable + u("continuar")
            val hashes = DeepSeekWebFingerprint.chain(system, next)
            val follow = requireNotNull(restored.find(hashes, next, "model", "account"))
            assertEquals("same-chat", follow.chatId)
            assertEquals(listOf(u("continuar")), follow.newTurns)
            assertEquals(completedKey, follow.matchedKey)
            assertEquals(follow, restored.fromConfirmed(latest, hashes, next))
            assertNull(restored.fromConfirmed(latest, DeepSeekWebFingerprint.chain("other", next), next))
            assertNull(restored.latest(scope, "model", "other-account"))
            assertNull(restored.latest("other-scope", "model", "account"))
        } finally { file.delete() }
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
            assertEquals(emptyMap<String, String>(), entry.instructionHashes)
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DeepSeekObservedSubmissionPersistenceTest {
    @Test fun unconfirmedLocatorSurvivesRestartAndDoesNotLeakAcrossScopesOrAccounts() {
        val folder = Files.createTempDirectory("deepseek-observed-test").toFile()
        val scope = java.util.UUID.randomUUID().toString()
        val original = DeepSeekObservedSubmission("request", "system", null, "prompt", true)
        try {
            val first = DeepSeekWebMessageLinks(folder)
            assertEquals(true, first.saveObserved(scope, "model", "account", original))
            val reopened = DeepSeekWebMessageLinks(folder)
            assertEquals(original, reopened.observed(scope, "model", "account"))
            val located = original.copy(chatId = "original-chat")
            assertEquals(true, reopened.saveObserved(scope, "model", "account", located))
            assertEquals(located, DeepSeekWebMessageLinks(folder).observed(scope, "model", "account"))
            assertNull(reopened.observed(scope, "other-model", "account"))
            assertNull(reopened.observed(scope, "model", "other-account"))
            assertNull(reopened.observed(java.util.UUID.randomUUID().toString(), "model", "account"))
            reopened.clearObserved(scope, "model", "account", "another-request")
            assertEquals(located, reopened.observed(scope, "model", "account"))
            reopened.clearObserved(scope, "model", "account", "request")
            assertNull(DeepSeekWebMessageLinks(folder).observed(scope, "model", "account"))
        } finally {
            folder.deleteRecursively()
        }
    }
}
