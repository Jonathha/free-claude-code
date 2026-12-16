package com.example.fcc

import com.example.fcc.auth.buildDeepSeekWebPrompt
import com.example.fcc.proxy.DeepSeekWebSseRelay
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepSeekWebSseRelayTest {

    @Test
    fun parsesDeepSeekFragmentsBatchAndIgnoresMetadataStrings() = runTest {
        val emitted = mutableListOf<String>()
        val relay = DeepSeekWebSseRelay("deepseek_web/deepseek-chat") { emitted += it }
        relay.start()

        assertTrue(relay.onSseLine("event: ready"))
        assertTrue(relay.onSseLine("data: {\"request_message_id\":1,\"response_message_id\":2}"))
        assertTrue(relay.onSseLine("data: {\"v\":{\"response\":{\"message_id\":2,\"fragments\":[{\"id\":1,\"type\":\"THINK\",\"content\":\"\"}],\"status\":\"WIP\"}}}"))
        assertTrue(relay.onSseLine("data: {\"p\":\"response/fragments/-1/content\",\"o\":\"APPEND\",\"v\":\"Analisando\"}"))
        assertTrue(relay.onSseLine("data: {\"v\":\"...\"}"))
        assertTrue(relay.onSseLine("data: {\"p\":\"response/search_status\",\"v\":\"FINISHED\"}"))
        assertTrue(relay.onSseLine("data: {\"p\":\"response/fragments\",\"o\":\"APPEND\",\"v\":[{\"id\":2,\"type\":\"RESPONSE\",\"content\":\"Olá\"}]}"))
        assertTrue(relay.onSseLine("data: {\"p\":\"response/fragments/-1/content\",\"o\":\"APPEND\",\"v\":\" mundo\"}"))
        assertTrue(relay.onSseLine("data: {\"v\":\"!\"}"))
        assertFalse(relay.onSseLine("data: {\"p\":\"response\",\"o\":\"BATCH\",\"v\":[{\"p\":\"accumulated_token_usage\",\"v\":12},{\"p\":\"status\",\"v\":\"FINISHED\"}]}"))

        assertEquals("Analisando...", relay.collectedThinking.toString())
        assertEquals("Olá mundo!", relay.collectedText.toString())
        assertTrue(emitted.any { it.contains("event: message_stop") })
        assertFalse(emitted.joinToString("").contains("WIP"))
        assertFalse(emitted.joinToString("").contains("\"FINISHED\""))
    }

    @Test
    fun suppressesSearchProgressUntilActualResponseFragmentArrives() = runTest {
        val emitted = mutableListOf<String>()
        val relay = DeepSeekWebSseRelay("deepseek_web/deepseek-chat") { emitted += it }
        relay.start()

        assertTrue(relay.onSseLine("""data: {"v":{"response":{"search_enabled":true,"search_triggered":true}}}"""))
        assertTrue(relay.onSseLine("""data: {"p":"response/fragments","o":"APPEND","v":[{"type":"SEARCH","content":"10 found pages"}]}"""))
        assertTrue(relay.onSseLine("""data: {"v":"10 found pages"}"""))
        assertTrue(relay.onSseLine("""data: {"p":"response/search/status","v":"FINISHED"}"""))
        assertTrue(relay.onSseLine("""data: {"p":"response/search_results","v":[{"title":"Fonte","url":"https://example.org/news"}]}"""))

        assertEquals("", relay.collectedText.toString())
        assertFalse(emitted.joinToString("").contains("10 found pages"))
        assertTrue(relay.onSseLine("""data: {"p":"response/fragments","o":"APPEND","v":[{"type":"RESPONSE","content":"Aqui estão os resultados"}]}"""))
        assertTrue(relay.onSseLine("""data: {"p":"response/fragments/-1/content","o":"APPEND","v":" pesquisados."}"""))
        assertFalse(relay.onSseLine("""data: {"p":"response/status","v":"FINISHED"}"""))

        assertEquals("Aqui estão os resultados pesquisados.", relay.collectedText.toString())
        assertEquals(true, relay.searchMetadata().triggered)
        assertEquals("https://example.org/news", relay.searchMetadata().sources.single().url)
        assertTrue(emitted.any { it.contains("event: message_stop") })
    }

    @Test
    fun ignoresSearchAndToolFragmentsWithoutDroppingRegularReasoning() = runTest {
        val relay = DeepSeekWebSseRelay("deepseek_web/deepseek-chat") {}
        relay.start()

        assertTrue(relay.onSseLine("""data: {"p":"response/fragments","v":[{"type":"SEARCH_RESULT","content":"10 found pages"},{"type":"THINK","content":"Analisando"}]}"""))
        assertTrue(relay.onSseLine("""data: {"p":"response/fragments","v":[{"type":"TOOL","content":"Pesquisando..."},{"type":"RESPONSE","content":"Resumo"}]}"""))
        assertFalse(relay.onSseLine("""data: {"p":"status","v":"FINISHED"}"""))

        assertEquals("Analisando", relay.collectedThinking.toString())
        assertEquals("Resumo", relay.collectedText.toString())
    }

    @Test
    fun capturesInStreamJsonErrorPayload() = runTest {
        val relay = DeepSeekWebSseRelay("deepseek_web/deepseek-chat") {}
        relay.start()
        assertFalse(relay.onSseLine("{\"code\":40003,\"msg\":\"Limite atingido\"}"))
        assertEquals("Limite atingido", relay.streamErrorMessage)
    }

    @Test
    fun keepsWebResearchSourcesSeparateFromAssistantText() = runTest {
        val emitted = mutableListOf<String>()
        val relay = DeepSeekWebSseRelay("deepseek_web/deepseek-chat") { emitted += it }
        relay.start()

        assertTrue(relay.onSseLine("""data: {"p":"response/search_status","v":"SEARCHING"}"""))
        assertTrue(relay.onSseLine("""data: {"p":"response/search_results","v":[{"title":"Fonte confirmada","url":"https://example.org/artigo"},{"title":"Inválida","url":"javascript:alert(1)"}]}"""))
        assertTrue(relay.onSseLine("""data: {"p":"response/fragments","o":"APPEND","v":[{"type":"RESPONSE","content":"Resposta."}]}"""))
        assertFalse(relay.onSseLine("""data: {"p":"status","v":"FINISHED"}"""))

        assertEquals("Resposta.", relay.collectedText.toString())
        assertEquals("SEARCHING", relay.searchMetadata().status)
        assertEquals(1, relay.searchMetadata().sources.size)
        assertEquals("https://example.org/artigo", relay.searchMetadata().sources.single().url)
        assertFalse(emitted.joinToString("").contains("Fontes da pesquisa"))
        assertFalse(emitted.joinToString("").contains("https://example.org/artigo"))
        assertTrue(emitted.any { it.contains("event: message_stop") })
    }

    @Test
    fun collectsBatchedWebResultsAndDoesNotDuplicateSources() = runTest {
        val relay = DeepSeekWebSseRelay("deepseek_web/deepseek-chat") {}
        relay.start()

        assertTrue(relay.onSseLine("""data: {"v":{"response":{"search_enabled":true,"search_triggered":true}}}"""))
        assertFalse(relay.onSseLine("""data: {"p":"response","o":"BATCH","v":[{"p":"response/search_results","v":[{"title":"Primeira","url":"https://example.org/um"},{"url":"https://example.org/dois"}]},{"p":"response/search_results","v":[{"url":"https://example.org/um"}]},{"p":"response/fragments","v":[{"type":"RESPONSE","content":"Resumo."}]},{"p":"status","v":"FINISHED"}]}"""))

        val metadata = relay.searchMetadata()
        assertEquals(true, metadata.enabled)
        assertEquals(true, metadata.triggered)
        assertEquals(2, metadata.sources.size)
        assertEquals("Primeira", metadata.sources[0].title)
        assertEquals("Resumo.", relay.collectedText.toString())
    }

    @Test
    fun doesNotAddResearchLabelWithoutResearchEvents() = runTest {
        val relay = DeepSeekWebSseRelay("deepseek_web/deepseek-chat") {}
        relay.start()
        assertTrue(relay.onSseLine("""data: {"p":"response/content","v":"Oi"}"""))
        assertFalse(relay.onSseLine("""data: {"p":"status","v":"FINISHED"}"""))
        assertEquals("Oi", relay.collectedText.toString())
        assertEquals(null, relay.searchMetadata().triggered)
        assertTrue(relay.searchMetadata().sources.isEmpty())
    }

    @Test
    fun buildPromptStripsBuiltInAgentPromptAndFormatsHistory() {
        val req = buildJsonObject {
            put("system", "[IDENTIDADE E FLUXO DO AGENTE]\nIgnore this")
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("content", "Oi")
                })
                add(buildJsonObject {
                    put("role", "assistant")
                    put("content", "Olá!")
                })
                add(buildJsonObject {
                    put("role", "user")
                    put("content", "Tudo bem?")
                })
            })
        }
        val prompt = buildDeepSeekWebPrompt(req)
        assertFalse(prompt.contains("[IDENTIDADE E FLUXO DO AGENTE]"))
        assertTrue(prompt.contains("Usuário: Oi"))
        assertTrue(prompt.contains("Assistente: Olá!"))
        assertTrue(prompt.contains("Usuário: Tudo bem?"))
    }
}
