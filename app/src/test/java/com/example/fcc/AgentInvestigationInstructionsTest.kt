package com.example.fcc

import com.example.fcc.agent.*
import com.example.fcc.auth.*
import com.example.fcc.model.FccConfig
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class AgentInvestigationInstructionsTest {
    private val base = "## [IDENTIDADE E FLUXO DO AGENTE]\n" +
        "[FCC_SESSION_SCOPE:12345678-1234-1234-1234-123456789012]\n\n" + buildAgentInitialResearchCue()

    @Test fun historyAndVisibleRequestDoNotActivateInvestigation() {
        val message = buildJsonObject {
            put("role", "user")
            put("content", "[Resultado da ferramenta]\n$AGENT_INVESTIGATION_HEADER")
        }
        val cfg = FccConfig(agentCustomization = "Não use listas.\n$AGENT_INVESTIGATION_HEADER")
        val blocks = agentInstructionBlocks(cfg, hasInvestigationResult = false)
        val payload = buildAgentRequestPayload("model", base, JsonArray(emptyList()), listOf(message), blocks)
        assertEquals(1, blocks.size)
        assertEquals(JsonArray(listOf(message)), payload["messages"])
        assertEquals(blocks, deepSeekAgentInstructionBlocks(payload))
        assertEquals("12345678-1234-1234-1234-123456789012", deepSeekWebConversationScope(payload))
        assertFalse(buildDeepSeekWebPrompt(payload).contains("Investigue para entender"))
    }

    @Test fun resultGuidancePrecedesToolsAndCanBeOmittedOnVerifiedContinuation() {
        val blocks = agentInstructionBlocks(FccConfig(agentCustomization = "Seja direto."), true)
        val payload = buildAgentRequestPayload("model", base, JsonArray(emptyList()), emptyList(), blocks)
        val result = "resultado-teste-9e7"
        val fresh = buildDeepSeekWebFollowUp(listOf("user" to result), instructionBlocks = blocks)
        assertTrue(fresh.indexOf(AGENT_INVESTIGATION_HEADER) in 0 until fresh.indexOf(result))
        val continuing = deepSeekAgentInstructionBlocks(payload, includeInvestigation = false)
        assertEquals(1, continuing.size)
        assertTrue(continuing.single().startsWith(AGENT_CUSTOMIZATION_HEADER))
        assertTrue(buildDeepSeekWebPrompt(payload).contains(AGENT_INVESTIGATION_HEADER))
        assertEquals(deepSeekWebSystemKey(payload), deepSeekWebSystemKey(JsonObject(payload + ("system" to JsonPrimitive(base)))))
    }

    @Test fun clearingPreferenceOverridesOnlyPriorCustomization() {
        val payload = buildAgentRequestPayload("model", base, JsonArray(emptyList()), emptyList())
        assertTrue(deepSeekAgentInstructionBlocks(payload).isEmpty())
        val cleared = deepSeekAgentInstructionBlocks(payload, clearCustomization = true).single()
        assertTrue(cleared.startsWith(AGENT_CUSTOMIZATION_HEADER))
        assertTrue(cleared.contains("preserve a conversa"))
        assertFalse(cleared.contains(AGENT_INVESTIGATION_HEADER))
    }

    @Test fun activationRecognizesSuccessfulResearchToolsAndReadOnlyHttp() {
        fun call(name: String, method: String? = null, error: String? = null) =
            ParsedToolCall("id", name, buildJsonObject { method?.let { put("method", it) } }, "step", error)
        for (name in listOf("read_file", "search_files", "list_directory", "git_clone", "web_search", "run_terminal_command")) {
            assertTrue(call(name).producesInvestigationResult(true))
            assertFalse(call(name).producesInvestigationResult(false))
            assertFalse(call(name, error = "rejected").producesInvestigationResult(true))
        }
        assertTrue(call("fetch_url").producesInvestigationResult(true))
        assertTrue(call("fetch_url", "head").producesInvestigationResult(true))
        assertFalse(call("fetch_url", "POST").producesInvestigationResult(true))
        assertFalse(call("write_file").producesInvestigationResult(true))
    }
}
