package com.example.fcc

import com.example.fcc.agent.AGENT_EFFORT_GUIDE
import com.example.fcc.agent.DEEPSEEK_PROGRESS_REMINDER
import com.example.fcc.agent.agentEffortBlocks
import com.example.fcc.agent.buildAgentRequestPayload
import com.example.fcc.auth.DeepSeekWebTerminal
import com.example.fcc.auth.buildDeepSeekWebFollowUp
import com.example.fcc.auth.buildDeepSeekWebPrompt
import com.example.fcc.auth.deepSeekAgentInstructionBlocks
import com.example.fcc.model.ReasoningPreference
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepSeekProviderPromptTest {
    @Test fun agentPromptIncludesDetectedEnvironmentAndActualToolSchema() {
        val system = """
            ## [IDENTIDADE E FLUXO DO AGENTE]
            Assistente Android

            ## [CAPACIDADES REAIS DO AMBIENTE ATUAL]
            - Binários detectados no shell: sh, grep

            ## [TERMINAL ANDROID OCULTO]
            Sem outras ferramentas.

            ## [PESQUISA WEB E NOTÍCIAS]
            Use somente ferramentas disponíveis.
        """.trimIndent()
        val request = buildJsonObject {
            put("system", system)
            put("tools", buildJsonArray {
                add(buildJsonObject { put("name", "run_terminal_command") })
            })
            put("messages", buildJsonArray {
                add(buildJsonObject { put("role", "user"); put("content", "Pesquise IA") })
            })
        }
        val terminal = requireNotNull(DeepSeekWebTerminal.forRequest(request, "abc123"))
        val prompt = buildDeepSeekWebPrompt(request, terminal)
        assertTrue(prompt.contains("Binários detectados no shell: sh, grep"))
        assertTrue(prompt.contains("expõe somente a ferramenta run_terminal_command"))
        assertTrue(prompt.contains("Use somente ferramentas disponíveis."))
        assertFalse(prompt.contains("## [TERMINAL ANDROID OCULTO]"))
    }

    @Test fun continuingBuiltInChatsKeepCompactProgressRulesWithoutRepeatingTheGuide() {
        fun request(level: ReasoningPreference) = buildAgentRequestPayload(
            "deepseek_web/deepseek-chat", "## [IDENTIDADE E FLUXO DO AGENTE]",
            JsonArray(emptyList()), emptyList(), agentEffortBlocks(level),
        )
        val turns = listOf("user" to "[Resultado da ferramenta]\nDados confirmados")
        val high = request(ReasoningPreference.HIGH)
        val follow = buildDeepSeekWebFollowUp(turns, instructionBlocks =
            deepSeekAgentInstructionBlocks(high, includeEffortGuide = false))
        assertTrue(follow.contains(DEEPSEEK_PROGRESS_REMINDER))
        assertFalse(follow.contains(AGENT_EFFORT_GUIDE))
        assertTrue(follow.endsWith(turns.single().second))

        val fullFollow = buildDeepSeekWebFollowUp(turns, instructionBlocks =
            deepSeekAgentInstructionBlocks(high, includeEffortGuide = true))
        assertEquals(1, fullFollow.split(DEEPSEEK_PROGRESS_REMINDER).size - 1)
        assertFalse(fullFollow.contains("[[FCC_WORK_BEGIN]]"))
        assertTrue(fullFollow.contains("[[FCC_ACTIVITY_UPDATE:"))

        val offFollow = buildDeepSeekWebFollowUp(turns, instructionBlocks =
            deepSeekAgentInstructionBlocks(request(ReasoningPreference.OFF), includeEffortGuide = false))
        assertTrue(offFollow.contains("Nível atual: Desligado."))
        assertFalse(offFollow.contains("FCC_ACTIVITY"))
        assertEquals(turns.single().second, buildDeepSeekWebFollowUp(turns))
    }

    @Test fun ordinaryChatKeepsItsCustomInstructionsWithoutTerminal() {
        val request = buildJsonObject {
            put("system", "Responda normalmente.")
            put("messages", buildJsonArray {
                add(buildJsonObject { put("role", "user"); put("content", "Eae") })
            })
        }
        val prompt = buildDeepSeekWebPrompt(request)
        assertTrue(prompt.contains("Responda normalmente."))
        assertTrue(prompt.contains("Eae"))
        assertFalse(prompt.contains("run_terminal_command"))
    }
}
