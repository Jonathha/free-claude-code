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
        assertTrue(follow.contains("Escreva uma nota pertinente antes de encerrar cada etapa"))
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

    @Test fun confirmedContinuationsSendOnlyChangedGuidanceAndCurrentToolMarker() {
        val system = "## [IDENTIDADE E FLUXO DO AGENTE]\n\n" +
            com.example.fcc.agent.buildAgentInitialResearchCue()
        fun request(level: ReasoningPreference, workspace: String = "/work", preference: String? = null,
                    investigated: Boolean = false, shell: Boolean = true) = buildAgentRequestPayload(
            "deepseek_web/deepseek-chat", system,
            if (shell) buildJsonArray { add(buildJsonObject { put("name", "run_terminal_command") }) }
            else JsonArray(emptyList()),
            emptyList(),
            withAgentEngineeringGuidance(agentEffortBlocks(level) +
                "${com.example.fcc.agent.AGENT_WORKSPACE_HEADER}\nWorkspace: $workspace" +
                listOfNotNull(preference?.let { "${com.example.fcc.agent.AGENT_CUSTOMIZATION_HEADER}\n$it" },
                    if (investigated) "${com.example.fcc.agent.AGENT_INVESTIGATION_HEADER}\nConfira a evidência." else null)),
        )
        val initial = request(ReasoningPreference.MEDIUM, preference = "Seja breve")
        val initialTerminal = requireNotNull(DeepSeekWebTerminal.forRequest(initial, "first"))
        val receipt = com.example.fcc.auth.deepSeekInstructionHashes(initial, initialTerminal)
        val turns = listOf("user" to "Continuar")
        val nextTerminal = requireNotNull(DeepSeekWebTerminal.forRequest(initial, "second"))
        assertEquals(initialTerminal.definitionsHash, nextTerminal.definitionsHash)
        val next = com.example.fcc.auth.planDeepSeekWebFollowUp(initial, turns, nextTerminal, receipt, true)
        assertEquals(receipt, next.instructionHashes)
        assertTrue(next.text.contains(nextTerminal.opening))
        assertFalse(next.text.contains(initialTerminal.opening))
        assertFalse(next.text.contains("DSML"))
        assertFalse(next.text.contains("Uma chamada por resposta"))
        assertFalse(next.text.contains(com.example.fcc.agent.AGENT_ENGINEERING_HEADER))
        assertFalse(next.text.contains(com.example.fcc.agent.AGENT_EFFORT_GUIDE_HEADER))
        assertFalse(next.text.contains(com.example.fcc.agent.AGENT_EFFORT_LEVEL_HEADER))
        assertFalse(next.text.contains(com.example.fcc.agent.AGENT_RESEARCH_HEADER))
        assertFalse(next.text.contains(com.example.fcc.agent.AGENT_WORKSPACE_HEADER))
        assertFalse(next.text.contains("Seja breve"))
        assertTrue(next.text.endsWith("Continuar"))

        val changed = request(ReasoningPreference.HIGH, "/work/sub", investigated = true)
        val changedTerminal = requireNotNull(DeepSeekWebTerminal.forRequest(changed, "third"))
        val delta = com.example.fcc.auth.planDeepSeekWebFollowUp(changed, turns, changedTerminal, receipt, true)
        assertTrue(delta.text.contains("Nível atual: Alto."))
        assertTrue(delta.text.contains("/work/sub"))
        assertTrue(delta.text.contains("foi limpa"))
        assertTrue(delta.text.contains("Confira a evidência."))
        assertFalse(delta.text.contains(com.example.fcc.agent.AGENT_ENGINEERING_HEADER))
        assertFalse(delta.text.contains(com.example.fcc.agent.AGENT_EFFORT_GUIDE_HEADER))
        val repeat = com.example.fcc.auth.planDeepSeekWebFollowUp(changed, turns, changedTerminal, delta.instructionHashes)
        assertFalse(repeat.text.contains("Confira a evidência."))
        assertFalse(repeat.text.contains("foi limpa"))

        val disabled = request(ReasoningPreference.HIGH, "/work/sub", investigated = true, shell = false)
        val disabledPlan = com.example.fcc.auth.planDeepSeekWebFollowUp(disabled, turns, null, delta.instructionHashes)
        assertTrue(disabledPlan.text.contains("Nenhuma ferramenta local"))
        val restored = com.example.fcc.auth.planDeepSeekWebFollowUp(changed, turns, changedTerminal, disabledPlan.instructionHashes)
        assertTrue(restored.text.contains("Esquema do terminal realmente disponível"))

        val unknown = com.example.fcc.auth.planDeepSeekWebFollowUp(initial, turns, nextTerminal, emptyMap())
        assertTrue(unknown.text.contains(com.example.fcc.agent.AGENT_ENGINEERING_GUIDANCE))
        assertTrue(unknown.text.contains(com.example.fcc.agent.DEEPSEEK_AGENT_EFFORT_GUIDE))
        assertTrue(unknown.text.contains(com.example.fcc.agent.AGENT_RESEARCH_HEADER))
        assertTrue(unknown.text.contains("Podem existir várias etapas consecutivas sem ferramentas"))
        assertTrue(unknown.text.contains("Uma tarefa simples pode exigir poucas etapas"))
        assertTrue(unknown.text.contains("Médio: desenvolva quantas etapas forem necessárias"))
        assertTrue(unknown.text.contains("Alto: aprofunde cada aspecto importante mais do que no Médio"))

        // An installed prompt update must reach an existing confirmed chat once, without replaying other guidance.
        val guideHeader = com.example.fcc.agent.AGENT_EFFORT_GUIDE_HEADER
        val oldReceipt = receipt + (guideHeader to com.example.fcc.auth.DeepSeekWebFingerprint.sha256Hex("guia anterior"))
        val refreshed = com.example.fcc.auth.planDeepSeekWebFollowUp(initial, turns, nextTerminal, oldReceipt, true)
        assertTrue(refreshed.text.contains(com.example.fcc.agent.DEEPSEEK_AGENT_EFFORT_GUIDE))
        assertFalse(refreshed.text.contains(com.example.fcc.agent.AGENT_ENGINEERING_HEADER))
        assertFalse(refreshed.text.contains(com.example.fcc.agent.AGENT_RESEARCH_HEADER))
        assertEquals(receipt, refreshed.instructionHashes)
        val afterRefresh = com.example.fcc.auth.planDeepSeekWebFollowUp(initial, turns, nextTerminal, refreshed.instructionHashes, true)
        assertFalse(afterRefresh.text.contains(guideHeader))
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
