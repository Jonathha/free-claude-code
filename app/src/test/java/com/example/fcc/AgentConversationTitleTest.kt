package com.example.fcc

import com.example.fcc.agent.CONVERSATION_TITLE_HEADER
import com.example.fcc.agent.ConversationTitleContext
import com.example.fcc.agent.isConversationTitleInstructionBlock
import com.example.fcc.config.ChatConversationRecord
import com.example.fcc.config.ChatMessageRecord
import com.example.fcc.ui.isTitlePersonalizationPending
import com.example.fcc.agent.CONVERSATION_TITLE_TOOL
import com.example.fcc.agent.INITIAL_CONVERSATION_TITLE_PROMPT
import com.example.fcc.agent.MAX_CONVERSATION_TITLE_LENGTH
import com.example.fcc.agent.buildAgentRequestPayload
import com.example.fcc.agent.conversationTitleSchema
import com.example.fcc.agent.normalizeConversationTitle
import com.example.fcc.agent.hasExplicitConversationRenameRequest
import com.example.fcc.agent.isConversationTitleReasonAllowed
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.deriveConversationTitle
import com.example.fcc.auth.DeepSeekWebTerminal
import com.example.fcc.auth.buildDeepSeekWebPrompt
import com.example.fcc.auth.buildDeepSeekWebFollowUp
import com.example.fcc.auth.deepSeekAgentInstructionBlocks
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentConversationTitleTest {
    @Test fun titleHasBoundedLengthAndOneLine() {
        assertEquals("Correção da barra lateral", normalizeConversationTitle("  Correção da\nbarra lateral  "))
        assertEquals(35, MAX_CONVERSATION_TITLE_LENGTH)
        val limit = "a".repeat(MAX_CONVERSATION_TITLE_LENGTH)
        assertEquals(limit, normalizeConversationTitle(limit))
        assertNull(normalizeConversationTitle(limit + "a"))
        assertNull(normalizeConversationTitle("   "))
        assertNull(normalizeConversationTitle("a\u0000b"))
    }

    @Test fun titleReasonsAreRestrictedToTheirContext() {
        assertTrue(isConversationTitleReasonAllowed("initial", true, false))
        assertFalse(isConversationTitleReasonAllowed("initial", false, false))
        assertFalse(isConversationTitleReasonAllowed("topic_change", true, false))
        assertTrue(isConversationTitleReasonAllowed("topic_change", false, false))
        assertFalse(isConversationTitleReasonAllowed("user_request", false, false))
        assertTrue(isConversationTitleReasonAllowed("user_request", false, true))
        assertFalse(isConversationTitleReasonAllowed("unknown", true, true))
        assertTrue(hasExplicitConversationRenameRequest("Renomeie este chat."))
        assertTrue(hasExplicitConversationRenameRequest("Muda o nome da conversa para Teste"))
        assertTrue(hasExplicitConversationRenameRequest("Muda o nome pra Teste"))
        assertTrue(hasExplicitConversationRenameRequest("Change the title of this chat to Test"))
        assertFalse(hasExplicitConversationRenameRequest("Altere o código do chat"))
        assertFalse(hasExplicitConversationRenameRequest("Renomeie o arquivo"))
        assertFalse(hasExplicitConversationRenameRequest("O erro é que a IA não renomeia o nome do chat"))
        assertFalse(hasExplicitConversationRenameRequest("Não mude o nome do chat"))
        assertTrue(hasExplicitConversationRenameRequest("Por favor, mude o nome do chat para Kotlin"))
        assertTrue(hasExplicitConversationRenameRequest("Pode renomear este chat?"))
    }

    @Test fun provisionalTitleAlsoRespectsTheLimit() {
        val title = deriveConversationTitle(listOf(ChatUiMessage(role = "user", text = "a".repeat(33) + "😀" + "b")))
        assertTrue(title.length <= MAX_CONVERSATION_TITLE_LENGTH)
        assertEquals("a".repeat(33) + "…", title)
    }

    @Test fun pendingTitleSurvivesUntilConfirmedAndPreservesExistingNames() {
        val user = ChatMessageRecord(role = "user", text = "Me ajuda com Kotlin")
        val legacy = ChatConversationRecord(title = user.text, messages = listOf(user))
        assertTrue(legacy.isTitlePersonalizationPending())
        assertFalse(legacy.copy(title = "Programação Kotlin").isTitlePersonalizationPending())
        assertFalse(legacy.copy(hasCustomTitle = true).isTitlePersonalizationPending())
        assertFalse(legacy.copy(titlePersonalizationPending = false).isTitlePersonalizationPending())
        assertTrue(legacy.copy(titlePersonalizationPending = true).isTitlePersonalizationPending())
    }

    @Test fun pendingTitleIsRetriedWithoutRepeatedRequestsAfterConfirmation() {
        val context = ConversationTitleContext(initial = true, explicitRename = false) { _, _ -> true }
        assertEquals(INITIAL_CONVERSATION_TITLE_PROMPT, context.instructionForTurn(1, false, ""))
        assertEquals(INITIAL_CONVERSATION_TITLE_PROMPT, context.instructionForTurn(2, false, ""))
        assertNull(context.instructionForTurn(3, false, ""))
        assertNull(context.instructionForTurn(2, true, ""))
        context.changed = true
        assertNull(context.instructionForTurn(2, false, ""))
        val established = ConversationTitleContext(initial = false, explicitRename = false) { _, _ -> true }
        val block = requireNotNull(established.instructionForTurn(1, false, "Programação Kotlin"))
        assertTrue(block.contains("Programação Kotlin"))
        assertTrue(isConversationTitleInstructionBlock(block))
        val request = buildAgentRequestPayload("deepseek_web/deepseek-chat", "## [IDENTIDADE E FLUXO DO AGENTE]",
            JsonArray(listOf(conversationTitleSchema())), emptyList(), listOf(block))
        assertTrue(deepSeekAgentInstructionBlocks(request).contains(block))
        assertFalse(isConversationTitleInstructionBlock(block + "\nOutra instrução"))
        assertNull(established.instructionForTurn(2, false, ""))
    }

    @Test fun deepSeekReceivesInitialCueAndCanRenameInSubsequentTurns() {
        val system = "## [IDENTIDADE E FLUXO DO AGENTE]"
        val tools = JsonArray(listOf(conversationTitleSchema()))
        val message = buildJsonObject {
            put("role", "user")
            put("content", "Corrija a barra lateral.")
        }
        val first = buildAgentRequestPayload("deepseek_web/deepseek-chat", system, tools,
            listOf(message), listOf(INITIAL_CONVERSATION_TITLE_PROMPT))
        val later = buildAgentRequestPayload("deepseek_web/deepseek-chat", system, tools, listOf(message))
        val terminal = requireNotNull(DeepSeekWebTerminal.forRequest(first, "title-test"))
        val firstPrompt = buildDeepSeekWebPrompt(first, terminal)
        assertEquals(1, firstPrompt.split(CONVERSATION_TITLE_HEADER).size - 1)
        assertFalse(buildDeepSeekWebPrompt(later, terminal).contains(CONVERSATION_TITLE_HEADER))
        val follow = buildDeepSeekWebFollowUp(listOf("user" to "Renomeie este chat."), terminal,
            deepSeekAgentInstructionBlocks(later))
        assertFalse(follow.contains(CONVERSATION_TITLE_HEADER))
        assertTrue(follow.contains(CONVERSATION_TITLE_TOOL))
        val frame = """<fcc-terminal:title-test>{"tool":"set_conversation_title","arguments":{"title":"Barra lateral","reason":"user_request"}}</fcc-terminal>"""
        assertEquals(CONVERSATION_TITLE_TOOL, terminal.parseCall(frame)?.name)
        val wrongChat = """<fcc-terminal:title-test>{"tool":"set_conversation_title","arguments":{"title":"Outro","reason":"user_request","conversation_id":"other"}}</fcc-terminal>"""
        assertNull(terminal.parseCall(wrongChat))
    }
}
