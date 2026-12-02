package com.example.fcc

import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelFallbackEntry
import com.example.fcc.model.ProviderCatalog
import com.example.fcc.model.ReasoningPreference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FccConfigTest {

    @Test
    fun catalogContainsAll61UpstreamProviders() {
        assertEquals(62, ProviderCatalog.ALL.size)
        val ids = ProviderCatalog.ALL.map { it.providerId }.toSet()
        assertEquals(62, ids.size)
        assertTrue("nvidia_nim" in ids)
        assertTrue("open_router" in ids)
        assertTrue("gemini" in ids)
        assertTrue("deepseek_web" in ids)
        assertTrue("groq" in ids)
        assertTrue("ollama" in ids)
        assertTrue("llamacpp" in ids)
        assertTrue("lmstudio" in ids)
    }

    @Test
    fun resolveRouteHandlesTiersNoThinkingAndFallbacks() {
        val cfg = FccConfig(
            model = "nvidia_nim/nvidia/nemotron-3-ultra-550b-a55b",
            modelOpus = "open_router/anthropic/claude-opus-4",
            modelHaiku = "groq/llama-3.1-8b-instant",
            reasoningPolicy = ReasoningPreference.HIGH,
            reasoningHaiku = ReasoningPreference.LOW,
            modelFallbacks = listOf(
                ModelFallbackEntry(
                    model = "gemini/gemini-2.5-flash",
                    reasoning = ReasoningPreference.MEDIUM,
                    apiKeyNumber = 2,
                )
            ),
        )

        val opusRoute = cfg.resolveRoute("claude-opus-4-6")
        assertEquals("open_router", opusRoute.primary.providerId)
        assertEquals("anthropic/claude-opus-4", opusRoute.primary.modelId)
        assertEquals(ReasoningPreference.HIGH, opusRoute.primary.reasoning)

        val haikuNoThink = cfg.resolveRoute("claude-haiku-4-5:no_thinking")
        assertEquals("groq", haikuNoThink.primary.providerId)
        assertEquals(ReasoningPreference.OFF, haikuNoThink.primary.reasoning)

        assertEquals(1, opusRoute.fallbacks.size)
        assertEquals("gemini", opusRoute.fallbacks[0].providerId)
        assertEquals(2, opusRoute.fallbacks[0].apiKeyNumber)
        assertEquals(ReasoningPreference.MEDIUM, opusRoute.fallbacks[0].reasoning)
    }

    @Test
    fun sharedKeysResolveForOpencodeAndZai() {
        val cfg = FccConfig(
            providerApiKeys = mapOf(
                "opencode_zen" to listOf("oc_key_1"),
                "zai" to listOf("zai_key_1"),
            )
        )
        assertEquals(listOf("oc_key_1"), cfg.apiKeysFor("opencode_go"))
        assertEquals(listOf("zai_key_1"), cfg.apiKeysFor("zai_api"))
    }
}
