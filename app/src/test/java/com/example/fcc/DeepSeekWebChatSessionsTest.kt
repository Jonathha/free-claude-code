package com.example.fcc

import com.example.fcc.auth.DeepSeekWebChatSessions
import com.example.fcc.auth.DeepSeekWebFingerprint
import com.example.fcc.auth.DeepSeekHistoryMessage
import com.example.fcc.auth.deepSeekFinishedRemoteReplyFor
import com.example.fcc.auth.deepSeekWebPromptHash
import com.example.fcc.auth.buildDeepSeekWebFollowUp
import com.example.fcc.auth.deepSeekChatIdFromUrl
import com.example.fcc.auth.deepSeekChatUrl
import com.example.fcc.auth.deepSeekWebSystemKey
import com.example.fcc.auth.deepSeekWebTurns
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DeepSeekWebChatSessionsTest {

    private fun u(t: String) = "user" to t
    private fun a(t: String) = "assistant" to t
    private fun hashes(sys: String, turns: List<Pair<String, String>>) = DeepSeekWebFingerprint.chain(sys, turns)
    private fun entry(chat: String = "chat1", model: String = "m", acc: String = "acc") =
        DeepSeekWebChatSessions.Entry(chat, model, acc)

    @Test
    fun firstMessageIsNeverAContinuation() {
        val s = DeepSeekWebChatSessions()
        val t = listOf(u("oi"))
        assertNull(s.take(hashes("S", t), t, "m", "acc"))
    }

    @Test
    fun continuationSendsOnlyNewMessageAndConsumesEntry() {
        val s = DeepSeekWebChatSessions()
        val t1 = listOf(u("oi"))
        s.put(hashes("S", t1).last(), entry())
        val t2 = listOf(u("oi"), a("olá"), u("tudo bem?"))
        val c = s.take(hashes("S", t2), t2, "m", "acc")
        assertNotNull(c)
        assertEquals("chat1", c!!.chatId)
        assertEquals(listOf(u("tudo bem?")), c.newTurns)
        assertEquals(0, s.size())
    }

    @Test
    fun regenerateAndEditsFallBack() {
        val s = DeepSeekWebChatSessions()
        val t2 = listOf(u("oi"), a("olá"), u("tudo bem?"))
        s.put(hashes("S", t2).last(), entry())
        assertNull(s.take(hashes("S", t2), t2, "m", "acc"))

        s.put(hashes("S", t2).last(), entry())
        val edited = listOf(u("oi"), a("olá"), u("outra coisa"))
        assertNull(s.take(hashes("S", edited), edited, "m", "acc"))

        s.put(hashes("S", t2).last(), entry())
        val editedOld = listOf(u("oi!"), a("olá"), u("tudo bem?"), a("sim"), u("ok"))
        assertNull(s.take(hashes("S", editedOld), editedOld, "m", "acc"))
    }

    @Test
    fun modelAccountOrSystemChangeFallsBack() {
        val s = DeepSeekWebChatSessions()
        val t2 = listOf(u("oi"), a("olá"), u("tudo bem?"))
        val t3 = t2 + listOf(a("sim"), u("ok"))
        s.put(hashes("S", t2).last(), entry())
        assertNull(s.take(hashes("S", t3), t3, "outro", "acc"))
        s.put(hashes("S", t2).last(), entry())
        assertNull(s.take(hashes("S", t3), t3, "m", "acc2"))
        s.put(hashes("S", t2).last(), entry())
        assertNull(s.take(hashes("OUTRO", t3), t3, "m", "acc"))
    }

    @Test
    fun agentToolResultIsTheOnlyNewTurn() {
        val s = DeepSeekWebChatSessions()
        val t1 = listOf(u("lista arquivos"))
        s.put(hashes("agente", t1).last(), entry("chatA"))
        val t2 = listOf(u("lista arquivos"), a("[tool:run_terminal_command {}]"), u("[Resultado da ferramenta] a b"))
        val c = s.take(hashes("agente", t2), t2, "m", "acc")
        assertNotNull(c)
        assertEquals("chatA", c!!.chatId)
        assertEquals(listOf(u("[Resultado da ferramenta] a b")), c.newTurns)
    }

    @Test
    fun lastTurnMustBeFromUser() {
        val s = DeepSeekWebChatSessions()
        s.put(hashes("S", listOf(u("oi"))).last(), entry())
        val t = listOf(u("oi"), a("x"))
        assertNull(s.take(hashes("S", t), t, "m", "acc"))
    }

    @Test
    fun storeIsBounded() {
        val s = DeepSeekWebChatSessions(2)
        s.put("a", entry("1")); s.put("b", entry("2")); s.put("c", entry("3"))
        assertEquals(2, s.size())
    }

    @Test
    fun fingerprintIsUnambiguous() {
        assertNotEquals(
            hashes("a", listOf(u("bc"))).last(),
            hashes("ab", listOf(u("c"))).last(),
        )
        assertNotEquals(
            hashes("s", listOf(u("a"), a("b"))).last(),
            hashes("s", listOf(u("ab"))).last(),
        )
    }

    @Test
    fun chatUrlHelpers() {
        assertEquals("1234-abcd", deepSeekChatIdFromUrl("https://chat.deepseek.com/a/chat/s/1234-abcd?x=1"))
        assertNull(deepSeekChatIdFromUrl("https://chat.deepseek.com/"))
        assertNull(deepSeekChatIdFromUrl(null))
        assertEquals("https://chat.deepseek.com/a/chat/s/zz", deepSeekChatUrl("https://chat.deepseek.com/", "zz"))
    }

    @Test
    fun builtInAgentSystemUsesFixedKeyAndOtherSystemsKeepText() {
        val agent = buildJsonObject { put("system", "[IDENTIDADE E FLUXO DO AGENTE]\ncwd: /a") }
        val agent2 = buildJsonObject { put("system", "[IDENTIDADE E FLUXO DO AGENTE]\ncwd: /b") }
        assertEquals(deepSeekWebSystemKey(agent), deepSeekWebSystemKey(agent2))
        val custom = buildJsonObject { put("system", "  Seja breve  ") }
        assertEquals("Seja breve", deepSeekWebSystemKey(custom))
    }

    @Test
    fun turnsSkipBlankMessages() {
        val req = buildJsonObject {
            put("messages", buildJsonArray {
                add(buildJsonObject { put("role", "user"); put("content", "Oi") })
                add(buildJsonObject { put("role", "assistant"); put("content", "   ") })
                add(buildJsonObject { put("role", "user"); put("content", "Tudo bem?") })
            })
        }
        assertEquals(listOf(u("Oi"), u("Tudo bem?")), deepSeekWebTurns(req))
    }

    @Test
    fun followUpSingleTurnIsSentRaw() {
        assertEquals("Tudo bem?", buildDeepSeekWebFollowUp(listOf(u("Tudo bem?"))))
    }

    @Test
    fun followUpMultipleTurnsAreLabeled() {
        val text = buildDeepSeekWebFollowUp(listOf(u("a"), a("b"), u("c")))
        assertEquals("Usuário: a\n\nAssistente: b\n\nUsuário: c", text)
    }

    @Test
    fun interruptedReplyIsRecoveredOnlyAfterExactRemoteConfirmation() {
        val prompt = "pedido anterior"
        val hash = deepSeekWebPromptHash(prompt)
        val user = DeepSeekHistoryMessage(1, null, "user", prompt, true, true)
        val answer = DeepSeekHistoryMessage(2, 1, "assistant", "Resposta concluída", true, true)
        assertEquals(true, deepSeekFinishedRemoteReplyFor(listOf(user, answer), hash))
        assertEquals(false, deepSeekFinishedRemoteReplyFor(listOf(user, answer.copy(finished = false)), hash))
        assertEquals(false, deepSeekFinishedRemoteReplyFor(listOf(user, answer.copy(parentId = 3)), hash))
        assertEquals(false, deepSeekFinishedRemoteReplyFor(listOf(user, answer.copy(textOnly = false)), hash))
        assertEquals(false, deepSeekFinishedRemoteReplyFor(listOf(user, answer.copy(text = "<fcc-terminal:old>")), hash))
        assertEquals(false, deepSeekFinishedRemoteReplyFor(listOf(user, answer), deepSeekWebPromptHash("outro pedido")))
    }
}
