package com.example.fcc

import com.example.fcc.agent.AGENT_EFFORT_GUIDE
import com.example.fcc.agent.AGENT_EFFORT_LEVEL_HEADER
import com.example.fcc.agent.DEEPSEEK_AGENT_EFFORT_GUIDE
import com.example.fcc.agent.DEEPSEEK_PROGRESS_REMINDER
import com.example.fcc.agent.agentEffortBlocks
import com.example.fcc.agent.withActualAgentEffort
import com.example.fcc.ui.components.pickerCustomModelRef
import com.example.fcc.agent.buildAgentRequestPayload
import com.example.fcc.auth.DeepSeekWebChatSessions
import com.example.fcc.auth.DeepSeekWebFingerprint
import com.example.fcc.auth.DeepSeekWebSessionDisk
import com.example.fcc.auth.buildDeepSeekWebPrompt
import com.example.fcc.auth.deepSeekAgentInstructionBlocks
import com.example.fcc.auth.deepSeekWebSystemKey
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ReasoningPreference
import com.example.fcc.ui.components.pickerEffort
import com.example.fcc.ui.components.pickerEfforts
import com.example.fcc.ui.components.pickerModels
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Test
import java.io.DataOutputStream
import java.io.File

class AdaptiveEffortTest {
    @Test fun freshAndContinuingRequestsUseCurrentLevelWithoutChangingSessionKey() {
        fun request(level: ReasoningPreference) = buildAgentRequestPayload(
            "deepseek_web/deepseek-chat", "## [IDENTIDADE E FLUXO DO AGENTE]",
            JsonArray(emptyList()), listOf(buildJsonObject { put("role", "user"); put("content", "Olá") }),
            agentEffortBlocks(level),
        )
        val medium = request(ReasoningPreference.MEDIUM)
        val high = request(ReasoningPreference.HIGH)
        assertTrue(AGENT_EFFORT_GUIDE.contains("antes da primeira ferramenta"))
        assertTrue(AGENT_EFFORT_GUIDE.contains("Refinamentos do mesmo foco"))
        assertTrue(AGENT_EFFORT_GUIDE.contains("Se a etapa de criação já estiver encerrada"))
        assertTrue(AGENT_EFFORT_GUIDE.contains("versão efetivamente salva"))
        val mediumPrompt = buildDeepSeekWebPrompt(medium)
        assertTrue(mediumPrompt.contains(DEEPSEEK_AGENT_EFFORT_GUIDE))
        assertFalse(mediumPrompt.contains(DEEPSEEK_PROGRESS_REMINDER))
        val continued = deepSeekAgentInstructionBlocks(high, includeEffortGuide = false)
        assertEquals(listOf("$AGENT_EFFORT_LEVEL_HEADER\nNível atual: Alto."), continued)
        assertEquals(deepSeekWebSystemKey(medium), deepSeekWebSystemKey(high))
        assertTrue(deepSeekAgentInstructionBlocks(high).contains(AGENT_EFFORT_GUIDE))
    }

    @Test fun pickerLimitsOpenAiAndKeepsWebAutomaticAndApiCustom() {
        val config = FccConfig(model = "openai/gpt-6.2", discoveredModels = mapOf(
            "openai" to listOf("gpt-5.3", "gpt-5.6", "gpt-6.0-luna", "gpt-6.2", "gpt-6.2-preview"),
            "deepseek_web" to listOf("deepseek-reasoner"),
            "deepseek" to listOf("custom-v3"),
        ))
        assertEquals(listOf("openai/gpt-6.0-luna", "openai/gpt-6.2", "openai/gpt-5.6"), pickerModels(config, "openai"))
        assertEquals(listOf("deepseek_web/deepseek-chat"), pickerModels(config, "deepseek_web"))
        assertTrue("deepseek/custom-v3" in pickerModels(config, "deepseek"))
        assertEquals(5, pickerEfforts.size)
        assertEquals(ReasoningPreference.MEDIUM, pickerEffort(ReasoningPreference.CLIENT))
        assertTrue(pickerModels(FccConfig(model = "openai/gpt-5.3"), "openai").isEmpty())
    }

    @Test fun explicitActiveRouteKeepsItsModelAndEffortEvenWithTierName() {
        val config = FccConfig(model = "anthropic/claude-opus-4", modelOpus = "openai/gpt-6.2",
            reasoningPolicy = ReasoningPreference.HIGH, reasoningOpus = ReasoningPreference.LOW)
        assertEquals(config.model, config.resolveRoute(config.model).primary.fullRef)
        assertEquals(ReasoningPreference.HIGH, config.resolveRoute(config.model).primary.reasoning)
        assertEquals("openai/gpt-6.2", config.resolveRoute("claude-opus").primary.fullRef)
    }

    @Test fun fallbackEffortMatchesActualRouteAndExternalPayloadIsPreserved() {
        val request = buildAgentRequestPayload("openai/gpt-6.2", "## [IDENTIDADE E FLUXO DO AGENTE]",
            JsonArray(emptyList()), emptyList(), agentEffortBlocks(ReasoningPreference.HIGH))
        val fallback = withActualAgentEffort(request, ReasoningPreference.LOW)
        assertEquals(request["messages"], fallback["messages"])
        assertEquals(request["tools"], fallback["tools"])
        assertEquals(listOf(AGENT_EFFORT_GUIDE, "$AGENT_EFFORT_LEVEL_HEADER\nNível atual: Baixo."),
            deepSeekAgentInstructionBlocks(fallback))
        assertSame(fallback, withActualAgentEffort(fallback, ReasoningPreference.LOW))
        val external = buildAgentRequestPayload("x", "Externo", JsonArray(emptyList()), emptyList())
        assertSame(external, withActualAgentEffort(external, ReasoningPreference.HIGH))
        assertEquals(ReasoningPreference.OFF, pickerEffort(ReasoningPreference.OFF))
    }

    @Test fun rejectsInvalidCustomModelAndDoesNotListStaleOpenAiIds() {
        assertNull(pickerCustomModelRef("deepseek", "deepseek/ "))
        assertNull(pickerCustomModelRef("deepseek", "a b"))
        assertNull(pickerCustomModelRef("deepseek", "a:no_thinking"))
        assertNull(pickerCustomModelRef("deepseek_web", "abc"))
        assertEquals("deepseek/custom-v3", pickerCustomModelRef("deepseek", " deepseek/custom-v3 "))
        val config = FccConfig(model = "openai/gpt-6.2-old", discoveredModels = mapOf(
            "openai" to listOf("gpt-5.6", "gpt-6.0-luna", "gpt-6.2")))
        assertFalse("openai/gpt-6.2-old" in pickerModels(config, "openai"))
    }

    @Test fun effortGuideConfirmationSurvivesSessionPersistenceAndOldDiskMigration() {
        val file = File.createTempFile("fcc-effort", ".bin")
        try {
            val disk = DeepSeekWebSessionDisk(file)
            val turns = listOf("user" to "a")
            val key = DeepSeekWebFingerprint.chain("sys", turns).last()
            val old = DeepSeekWebChatSessions.Entry("chat", "m", "account", true, true)
            DataOutputStream(file.outputStream()).use {
                it.writeInt(0x44534332); it.writeInt(1)
                it.writeUTF(key); it.writeUTF("chat"); it.writeUTF("m"); it.writeUTF("account")
                it.writeBoolean(true); it.writeBoolean(true)
            }
            assertEquals(old, disk.load(8).single().second)
            val sessions = DeepSeekWebChatSessions(8, disk)
            assertTrue(sessions.put(key, old.copy(effortGuideSeen = true)))
            val continued = turns + listOf("assistant" to "b", "user" to "c")
            val restored = DeepSeekWebChatSessions(8, disk)
                .find(DeepSeekWebFingerprint.chain("sys", continued), continued, "m", "account")
            assertTrue(restored!!.effortGuideSeen)
            assertTrue(restored.investigationSeen)
            assertTrue(restored.customizationApplied)
        } finally { file.delete() }
    }
}
