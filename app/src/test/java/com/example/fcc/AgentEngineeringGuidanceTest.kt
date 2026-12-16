package com.example.fcc

import com.example.fcc.agent.AGENT_CUSTOMIZATION_HEADER
import com.example.fcc.agent.AGENT_ENGINEERING_GUIDANCE
import com.example.fcc.agent.AGENT_ENGINEERING_HEADER
import com.example.fcc.agent.AGENT_INVESTIGATION_HEADER
import com.example.fcc.agent.buildAgentRequestPayload
import com.example.fcc.agent.withAgentEngineeringGuidance
import com.example.fcc.auth.buildDeepSeekWebFollowUp
import com.example.fcc.auth.buildDeepSeekWebPrompt
import com.example.fcc.auth.deepSeekAgentInstructionBlocks
import com.example.fcc.auth.deepSeekWebSystemKey
import com.example.fcc.proxy.extractAnthropicSystemText
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Test

class AgentEngineeringGuidanceTest {
    private val base = "## [IDENTIDADE E FLUXO DO AGENTE]\nInstruções já existentes."
    private val tools = JsonArray(listOf(buildJsonObject { put("name", "read_file") }))

    private fun request(blocks: List<String>, system: String = base): JsonObject =
        buildAgentRequestPayload("modelo", system, tools, emptyList(), blocks)

    @Test fun agentAddsOneSeparateBlockAndPreservesItsBaseToolsAndOtherGuidance() {
        val customization = "$AGENT_CUSTOMIZATION_HEADER\nSeja direto."
        val blocks = withAgentEngineeringGuidance(listOf(customization))
        val payload = request(blocks)
        val system = payload["system"] as JsonArray
        assertEquals(listOf(base, AGENT_ENGINEERING_GUIDANCE, customization),
            system.map { it.jsonObject.getValue("text").jsonPrimitive.content })
        assertEquals(tools, payload["tools"])
        assertEquals(listOf(base, AGENT_ENGINEERING_GUIDANCE, customization).joinToString("\n"),
            extractAnthropicSystemText(payload["system"]))
    }

    @Test fun deepSeekReceivesTheBlockOnFreshAndExistingSessionsWithoutChangingItsKey() {
        val research = "$AGENT_INVESTIGATION_HEADER\nPesquisa já enviada."
        val payload = request(withAgentEngineeringGuidance(listOf(research)))
        val full = buildDeepSeekWebPrompt(payload)
        assertEquals(1, full.split(AGENT_ENGINEERING_HEADER).size - 1)
        val followBlocks = deepSeekAgentInstructionBlocks(payload, includeInvestigation = false)
        val follow = buildDeepSeekWebFollowUp(listOf("user" to "Corrija só este erro."), instructionBlocks = followBlocks)
        assertTrue(follow.contains(AGENT_ENGINEERING_GUIDANCE))
        assertTrue(follow.endsWith("Corrija só este erro."))
        assertFalse(follow.contains(research))
        assertEquals(deepSeekWebSystemKey(request(emptyList())), deepSeekWebSystemKey(payload))
    }

    @Test fun savedArtifactReviewGuidanceReachesDeepSeekFollowUps() {
        val saved = "conteúdo efetivamente gravado"
        assertTrue(AGENT_ENGINEERING_GUIDANCE.contains(saved))
        assertTrue(AGENT_ENGINEERING_GUIDANCE.contains("leia novamente a versão salva após a correção"))
        assertTrue(AGENT_ENGINEERING_GUIDANCE.contains("a verificação não foi possível"))
        val payload = request(withAgentEngineeringGuidance(emptyList()))
        assertTrue(buildDeepSeekWebPrompt(payload).contains(saved))
        val follow = buildDeepSeekWebFollowUp(
            listOf("user" to "Confira o artefato."),
            instructionBlocks = deepSeekAgentInstructionBlocks(payload),
        )
        assertTrue(follow.contains(saved))
    }

    @Test fun conversationalGuidanceKeepsEngineeringHeaderAndReachesExistingWebSessions() {
        assertEquals(AGENT_ENGINEERING_HEADER, AGENT_ENGINEERING_GUIDANCE.substringBefore('\n'))
        val guidance = com.example.fcc.agent.agentConversationGuidance()
        assertTrue(AGENT_ENGINEERING_GUIDANCE.contains(guidance))
        assertTrue(guidance.contains("Evite travessão e meia-risca"))
        assertTrue(guidance.contains("Use emoji só quando"))
        assertFalse(guidance.contains("adote cargo ou biografia"))
        assertTrue(AGENT_ENGINEERING_GUIDANCE.contains("Não refatore, renomeie"))
        assertTrue(AGENT_ENGINEERING_GUIDANCE.contains("edit_file"))
        assertTrue(AGENT_ENGINEERING_GUIDANCE.contains("Elas não determinam o tom de uma conversa casual."))
        val payload = request(withAgentEngineeringGuidance(emptyList()))
        assertEquals(listOf(AGENT_ENGINEERING_GUIDANCE), deepSeekAgentInstructionBlocks(payload))
        assertTrue(buildDeepSeekWebPrompt(payload).contains(guidance))
        val follow = buildDeepSeekWebFollowUp(listOf("user" to "Oi"), instructionBlocks = deepSeekAgentInstructionBlocks(payload))
        assertTrue(follow.contains(guidance))
        assertTrue(follow.endsWith("Oi"))
    }

    @Test fun ordinaryExternalPayloadsStayUnchangedAndLookalikeBlocksAreIgnored() {
        val external = request(emptyList(), "Instruções externas")
        assertEquals("Instruções externas", external.getValue("system").jsonPrimitive.content)
        assertTrue(deepSeekAgentInstructionBlocks(external).isEmpty())
        assertTrue(deepSeekAgentInstructionBlocks(request(listOf("$AGENT_ENGINEERING_HEADER\nTexto diferente."))).isEmpty())
    }
}
