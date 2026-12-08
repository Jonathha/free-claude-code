package com.example.fcc

import com.example.fcc.agent.*
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Test

class AgentNewsScopeTest {
    @Test fun broadNewsUsesInternationalTopicsInTwoEditions() {
        val feeds = newsFeedUrls("", 1)
        assertEquals(listOf("US", "BR"), feeds.map { it.queryParameter("gl") })
        assertTrue(feeds.all { it.encodedPath.endsWith("/topic/WORLD") })
    }

    @Test fun aSiteRequestUsesOnlyOneSearchAndAcceptsExactDomainOrSubdomain() {
        val query = "IA site:tecmundo.com.br"
        assertEquals("IA site:tecmundo.com.br when:1d", newsFeedUrls(query,1).single().queryParameter("q"))
        val domains = newsSiteDomains(query)
        fun result(host: String) = buildJsonObject { put("url", "https://$host/materia") }
        assertTrue(matchesNewsSiteScope(result("www.tecmundo.com.br"), domains))
        assertFalse(matchesNewsSiteScope(result("tecmundo.com.br.example.org"), domains))
        assertFalse(matchesNewsSiteScope(result("nottecmundo.com.br"), domains))
        val aggregator = buildJsonObject {
            put("url", "https://news.google.com/rss/articles/example")
            put("link_kind", "aggregator")
            put("source_url", "https://www.tecmundo.com.br")
        }
        assertTrue(matchesNewsSiteScope(aggregator, domains))
    }

    @Test fun bothPromptPhasesPreserveExplicitScopeAndDefaultToGlobalResearch() {
        for (prompt in listOf(buildAgentInitialResearchCue(), buildAgentResearchPrompt())) {
            assertTrue(prompt.contains("pesquise o mundo por padrão"))
            assertTrue(prompt.contains("sem quotas fixas"))
            assertFalse(prompt.contains("10 a 20 fontes distintas"))
            assertTrue(prompt.contains("consulte apenas esse site"))
            assertTrue(prompt.contains("fontes primárias"))
        }
    }
}
