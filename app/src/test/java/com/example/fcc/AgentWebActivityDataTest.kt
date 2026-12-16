package com.example.fcc

import com.example.fcc.agent.AgentStepRecord
import com.example.fcc.agent.AgentStepStatus
import com.example.fcc.ui.components.agentWebActivity
import org.junit.Assert.*
import org.junit.Test

class AgentWebActivityDataTest {
    @Test fun webSearchUsesStructuredSourcesAndRejectsUnsafeLinks() {
        val step = AgentStepRecord(title = "Busca", toolName = "web_search", status = AgentStepStatus.DONE)
        val data = requireNotNull(agentWebActivity(step, """{"query":"Kotlin"}""",
            """[{"url":"https://kotlinlang.org/docs/","title":"Kotlin docs"},{"url":"javascript:alert(1)"},{"url":"https://user:pass@example.com/"}]"""))
        assertEquals("Kotlin", data.request)
        assertEquals("Kotlin docs", data.sources.single().title)
        assertEquals("kotlinlang.org", data.sources.single().host)
        assertNull(agentWebActivity(step.copy(status = AgentStepStatus.ERROR), "{}", "[]"))
    }

    @Test fun pageActionsAreOnlyForSuccessfulPlainWebReads() {
        val step = AgentStepRecord(title = "Página", toolName = "fetch_url", status = AgentStepStatus.DONE)
        val result = """{"status":200,"final_url":"https://example.com/docs","body":"text"}"""
        val req = """{"url":"https://example.com/docs"}"""
        assertEquals("https://example.com/docs", agentWebActivity(step, req, result)?.sources?.single()?.url)
        assertNull(agentWebActivity(step, """{"url":"https://example.com/docs","method":"POST"}""", result))
        assertNull(agentWebActivity(step, """{"url":"https://example.com/docs","headers":{"Authorization":"[REDACTED]"}}""", result))
    }
}
