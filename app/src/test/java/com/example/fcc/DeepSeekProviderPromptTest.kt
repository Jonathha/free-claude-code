package com.example.fcc

import com.example.fcc.agent.AGENT_EFFORT_GUIDE
import com.example.fcc.agent.DEEPSEEK_PROGRESS_REMINDER
import com.example.fcc.agent.agentEffortBlocks
import com.example.fcc.agent.buildAgentRequestPayload
import com.example.fcc.agent.withAgentEngineeringGuidance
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
            JsonArray(emptyList()), emptyList(), withAgentEngineeringGuidance(agentEffortBlocks(level)),
        )
        val turns = listOf("user" to "[Resultado da ferramenta]\nDados confirmados")
        val high = request(ReasoningPreference.HIGH)
        val initial = buildDeepSeekWebPrompt(high)
        assertFalse(initial.contains(DEEPSEEK_PROGRESS_REMINDER))
        assertTrue(initial.contains("[[FCC_WORK_BEGIN]]"))
        assertTrue(initial.contains("[[FCC_WORK_END]]"))
        assertEquals(1, initial.split("Exemplo de protocolo (adapte títulos e conteúdo ao pedido):").size - 1)
        assertTrue(initial.contains("antes da primeira ferramenta"))
        assertTrue(initial.contains("Refinamentos do mesmo foco"))
        assertTrue(initial.contains("conteúdo efetivamente gravado"))
        val follow = buildDeepSeekWebFollowUp(turns, instructionBlocks =
            deepSeekAgentInstructionBlocks(high, includeEffortGuide = false))
        assertTrue(follow.contains(DEEPSEEK_PROGRESS_REMINDER))
        assertTrue(follow.contains("[[FCC_WORK_BEGIN]]"))
        assertTrue(follow.contains("[[FCC_WORK_END]]"))
        assertTrue(follow.contains("Não gere blocos vazios"))
        assertFalse(follow.contains("Exemplo de protocolo (adapte títulos e conteúdo ao pedido):"))
        assertTrue(follow.contains("antes da primeira ferramenta"))
        assertTrue(follow.contains("Refinamentos do mesmo foco"))
        assertTrue(follow.contains("Se a etapa de criação já estiver encerrada"))
        assertTrue(follow.contains("conteúdo efetivamente gravado"))
        assertFalse(follow.contains(AGENT_EFFORT_GUIDE))
        assertTrue(follow.endsWith(turns.single().second))

        val fullFollow = buildDeepSeekWebFollowUp(turns, instructionBlocks =
            deepSeekAgentInstructionBlocks(high, includeEffortGuide = true))
        assertFalse(fullFollow.contains(DEEPSEEK_PROGRESS_REMINDER))
        assertTrue(fullFollow.contains("[[FCC_WORK_BEGIN]]"))
        assertTrue(fullFollow.contains("[[FCC_WORK_END]]"))
        assertEquals(1, fullFollow.split("Exemplo de protocolo (adapte títulos e conteúdo ao pedido):").size - 1)
        assertTrue(fullFollow.contains("[[FCC_ACTIVITY_UPDATE:"))

        val offFollow = buildDeepSeekWebFollowUp(turns, instructionBlocks =
            deepSeekAgentInstructionBlocks(request(ReasoningPreference.OFF), includeEffortGuide = false))
        assertTrue(offFollow.contains("Nível atual: Desligado."))
        assertTrue(offFollow.contains("conteúdo efetivamente gravado"))
        assertFalse(offFollow.contains("FCC_ACTIVITY"))
        assertEquals(turns.single().second, buildDeepSeekWebFollowUp(turns))
    }

    @Test fun initialResearchContractIsIncludedOnlyOnceAndRemainsInFollowUp() {
        val citation = com.example.fcc.agent.RESEARCH_CITATION_INSTRUCTION
        val request = buildJsonObject {
            put("system", "## [IDENTIDADE E FLUXO DO AGENTE]\n\n" +
                com.example.fcc.agent.buildAgentInitialResearchCue())
            put("tools", buildJsonArray {
                add(buildJsonObject { put("name", "run_terminal_command") })
            })
        }
        val terminal = requireNotNull(DeepSeekWebTerminal.forRequest(request, "abc123"))
        assertEquals(1, buildDeepSeekWebPrompt(request, terminal).split(citation).size - 1)
        assertTrue(terminal.followUpNotice.contains(citation))
        assertTrue(terminal.followUpNotice.contains(terminal.opening))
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
