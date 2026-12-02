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
    fun capturesInStreamJsonErrorPayload() = runTest {
        val relay = DeepSeekWebSseRelay("deepseek_web/deepseek-chat") {}
        relay.start()
        assertFalse(relay.onSseLine("{\"code\":40003,\"msg\":\"Limite atingido\"}"))
        assertEquals("Limite atingido", relay.streamErrorMessage)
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
