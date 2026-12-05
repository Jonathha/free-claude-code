package com.example.fcc

import com.example.fcc.auth.DeepSeekWebTerminal
import com.example.fcc.auth.buildDeepSeekWebPrompt
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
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
