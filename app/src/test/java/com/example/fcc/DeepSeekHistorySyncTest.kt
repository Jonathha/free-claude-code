package com.example.fcc

import com.example.fcc.auth.DeepSeekHistoryMessage
import com.example.fcc.auth.DeepSeekRecoveryDecision
import com.example.fcc.auth.classifyDeepSeekRecovery
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.collectDeepSeekRecoveryHistory
import com.example.fcc.auth.deepSeekHistorySuffix
import com.example.fcc.auth.deepSeekWebPromptHash
import com.example.fcc.auth.parseDeepSeekHistory
import org.junit.Assert.*
import org.junit.Test

class DeepSeekHistorySyncTest {
    private val chat = "example-chat"
    private val prompt = "[Instruções]\nConfiguração local\n\nOlá"
    private fun msg(id: Long, parent: Long?, role: String, text: String, finished: Boolean = true) =
        DeepSeekHistoryMessage(id, parent, role, text, finished, true)

    private val base = listOf(msg(1, null, "user", prompt), msg(2, 1, "assistant", "Oi!"))
    private val pc = listOf(msg(3, 2, "user", "Mensagem no PC"), msg(4, 3, "assistant", "Resposta do PC"))
    private fun suffix(branch: List<DeepSeekHistoryMessage>) =
        deepSeekHistorySuffix(branch, deepSeekWebPromptHash(prompt), "Oi!")

    @Test fun onlyNewFinishedPairsAreImported() {
        assertEquals(pc, suffix(base + pc))
        assertEquals(emptyList<DeepSeekHistoryMessage>(), suffix(base))
        assertNull(suffix(base + pc.take(1)))
        assertNull(suffix(base + pc.dropLast(1) + pc.last().copy(finished = false)))
        assertNull(suffix(base + pc.dropLast(1) + pc.last().copy(textOnly = false)))
    }

    @Test fun editedOrAmbiguousAnchorDoesNotOverwriteHistory() {
        assertNull(suffix(listOf(base[0], base[1].copy(text = "Outra resposta")) + pc))
        assertNull(suffix(base + pc + msg(5, 4, "user", prompt) + msg(6, 5, "assistant", "Oi!")))
        val repeated = base + pc + msg(5, 4, "user", prompt) + msg(6, 5, "assistant", "Oi!")
        assertEquals(emptyList<DeepSeekHistoryMessage>(), deepSeekHistorySuffix(
            repeated, deepSeekWebPromptHash(prompt), "Oi!", 5L to 6L,
        ))
    }

    @Test fun activityMarkersAreNotImportedAndPrivateThinkingIsNotDisplayed() {
        val original = base[1].copy(text = "[[FCC_ACTIVITY: Analisando]]\nOi!")
        assertEquals(pc, suffix(listOf(base[0], original) + pc))
        assertNull(suffix(base + pc.dropLast(1) + pc.last().copy(text = "<fcc-terminal:example>")))
        for (marker in listOf("[[fcc_work_begin]]", "[[FCC_WORK_END]]", "[[fcc_activity_update: teste]]", "[[FCC_FINAL]]", "[[FCC_UPDATE]]", "[tool:read_file {}]", "[FCC_PENDING_TOOL]", "[MEMÓRIA INTERNA DE CONTINUIDADE teste]", "[Instruções]")) {
            assertNull(suffix(base + pc.dropLast(1) + pc.last().copy(text = marker + "\nNotas")))
        }
    }

    @Test fun publicHistoryProjectionHidesActualToolFramesAndWorkNotes() {
        val frame = "<fcc-terminal:old-request>{\"command\":\"pwd\"}</fcc-terminal>"
        val raw = "[[FCC_WORK_BEGIN]]\n[[FCC_ACTIVITY: Preparando]]\nnota interna\n[[FCC_ACTIVITY_DONE]]\n" +
            "[[FCC_WORK_END]]\n[[FCC_UPDATE]]\nVou conferir.\n$frame\n"
        val visible = com.example.fcc.auth.deepSeekHistoryPublicText(raw)
        assertEquals("Vou conferir.\n\n", visible)
        assertFalse(visible.contains("FCC_"))
        assertFalse(visible.contains("pwd"))
        val literal = "Exemplo de sintaxe: $frame"
        assertEquals(literal, com.example.fcc.auth.deepSeekHistoryPublicText(literal))
        val records = "Antes\n[tool:read_file {}]\n[Resultado da ferramenta]\nJSON interno\n[[FCC_FINAL]]\nDepois"
        assertEquals("Antes\nDepois", com.example.fcc.auth.deepSeekHistoryPublicText(records))
        val dsml = "Antes\n<｜｜DSML｜｜calls>\n<｜｜DSML｜｜invoke name=\"web_search\">\n</｜｜DSML｜｜invoke>\n</｜｜DSML｜｜calls>\n[[FCC_FINAL]]\nDepois"
        assertEquals("Antes\n\nDepois", com.example.fcc.auth.deepSeekHistoryPublicText(dsml))
        assertNull(suffix(base + pc.dropLast(1) + pc.last().copy(text = "[[FCC_UPDATE]]\nVou continuar.")))
    }

    @Test fun appCitationMarkersDoNotInvalidateTheCleanLocalAnchor() {
        val original = base[1].copy(text = "Oi!〔FCC:S012345abcdef〕")
        assertEquals(pc, suffix(listOf(base[0], original) + pc))
    }

    @Test fun emptyHistoryMustBeExplicitAndBelongToTheRequestedSession() {
        val raw = """{"code":0,"data":{"biz_code":0,"biz_data":{"chat_session":{"id":"example-chat","current_message_id":null},"chat_messages":[]}}}"""
        assertEquals(emptyList<DeepSeekHistoryMessage>(), parseDeepSeekHistory(raw, chat))
        assertEquals(emptyList<DeepSeekHistoryMessage>(), parseDeepSeekHistory(raw.replace("null", "0"), chat))
        assertNull(parseDeepSeekHistory(raw, "another-chat"))
        assertNull(parseDeepSeekHistory(raw.replace(",\"current_message_id\":null", ""), chat))
        assertNull(parseDeepSeekHistory(raw.replace("\"chat_messages\":[]", "\"chat_messages\":[],\"has_more\":true"), chat))
        assertNull(parseDeepSeekHistory(raw.replace("null", "42"), chat))
    }

    @Test fun interruptedTurnRecoveryDistinguishesEmptyFinishedAndUnknownStates() {
        val hash = deepSeekWebPromptHash(prompt)
        fun decision(branch: List<DeepSeekHistoryMessage>?, full: Boolean = true,
                     anchor: Boolean = false, expected: String? = null, prior: Boolean = false) =
            classifyDeepSeekRecovery(branch, hash, full, anchor, expected, prior)

        assertEquals(DeepSeekRecoveryDecision.REPLY_CONFIRMED, decision(base))
        assertEquals(DeepSeekRecoveryDecision.EMPTY_REPLY, decision(listOf(base[0], base[1].copy(text = ""))))
        assertEquals(DeepSeekRecoveryDecision.EMPTY_SESSION, decision(emptyList()))
        assertEquals(DeepSeekRecoveryDecision.UNCONFIRMED, decision(emptyList(), anchor = true))
        assertEquals(DeepSeekRecoveryDecision.UNCONFIRMED, decision(emptyList(), full = false))
        assertEquals(DeepSeekRecoveryDecision.UNCONFIRMED, decision(null))
        assertEquals(DeepSeekRecoveryDecision.UNCONFIRMED, decision(base.take(1)))
        assertEquals(DeepSeekRecoveryDecision.UNCONFIRMED, decision(listOf(base[0], base[1].copy(finished = false))))
        assertEquals(DeepSeekRecoveryDecision.UNCONFIRMED, decision(listOf(base[0], base[1].copy(textOnly = false))))
        assertEquals(DeepSeekRecoveryDecision.UNCONFIRMED, decision(base, expected = "Outra resposta"))
        assertEquals(DeepSeekRecoveryDecision.UNCONFIRMED, decision(listOf(base[0], base[1].copy(text = "<fcc-terminal:old>"))))
        assertEquals(DeepSeekRecoveryDecision.UNCONFIRMED, decision(base + pc, prior = true))
        assertEquals(DeepSeekRecoveryDecision.PRIOR_REPLY_CONFIRMED, decision(pc, prior = true))
        assertEquals(DeepSeekRecoveryDecision.UNCONFIRMED, decision(pc, prior = false))
    }

    @Test fun repeatedLocalFailuresKeepTheOriginalInterruptedTurnAsARecoveryCandidate() {
        fun pair(id: String, detail: String, error: Boolean, scope: String? = null) = listOf(
            ChatUiMessage(id = id, role = "user", text = id, editScope = scope),
            ChatUiMessage(role = "assistant", text = detail, isError = error, modelLabel = "deepseek-chat"),
        )
        val completed = pair("confirmed", "Resposta", false)
        val original = pair("original", "CHALLENGE_REQUIRED", true)
        val failed = pair("blocked", "Continuidade do DeepSeek Web não confirmada.", true)
        val localFailure = pair("local", "Falha local", true)
        val history = collectDeepSeekRecoveryHistory(completed + original + failed + localFailure)
        assertEquals(listOf("local", "blocked", "original", "confirmed"), history.map { it.messageId })
        assertTrue(history.any { it.unconfirmed })
        assertEquals("Resposta", history.last().answerText)
        assertNull(history[2].answerText)
        assertEquals(listOf("local", "edited"), collectDeepSeekRecoveryHistory(
            completed + original + pair("edited", "CHALLENGE_REQUIRED", true, "edited-branch") + localFailure,
        ).map { it.messageId })
    }

    @Test fun parserUsesActiveBranchAndRejectsBrokenOrWrongSession() {
        val raw = """
            {"code":0,"data":{"biz_code":0,"biz_data":{
              "chat_session":{"id":"example-chat","current_message_id":4},
              "chat_messages":[
                {"message_id":1,"parent_id":null,"role":"USER","status":"FINISHED","fragments":[{"type":"REQUEST","content":"Olá"}]},
                {"message_id":2,"parent_id":1,"role":"ASSISTANT","status":"FINISHED","fragments":[{"type":"THINK","content":"interno"},{"type":"RESPONSE","content":"Oi!"}]},
                {"message_id":3,"parent_id":2,"role":"USER","status":"FINISHED","fragments":[{"type":"REQUEST","content":"PC"}]},
                {"message_id":4,"parent_id":3,"role":"ASSISTANT","status":"FINISHED","fragments":[{"type":"RESPONSE","content":"Tudo certo"}]},
                {"message_id":5,"parent_id":3,"role":"ASSISTANT","status":"FINISHED","fragments":[{"type":"RESPONSE","content":"Outra versão"}]}
              ]}}}
        """.trimIndent()
        val branch = requireNotNull(parseDeepSeekHistory(raw, chat))
        assertEquals(listOf(1L, 2L, 3L, 4L), branch.map { it.id })
        assertEquals("Oi!", branch[1].text)
        assertNull(parseDeepSeekHistory(raw, "wrong-chat"))
        assertNull(parseDeepSeekHistory(raw.replace("\"parent_id\":3", "\"parent_id\":99"), chat))
        assertNull(parseDeepSeekHistory(raw.replace("\"current_message_id\":4", "\"current_message_id\":99"), chat))
        assertNull(parseDeepSeekHistory(raw.replace("\"message_id\":5", "\"message_id\":4"), chat))
    }
}
