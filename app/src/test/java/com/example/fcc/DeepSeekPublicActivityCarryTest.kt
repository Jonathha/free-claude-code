package com.example.fcc

import com.example.fcc.agent.AgentStepRecord
import com.example.fcc.agent.AgentStepStatus
import com.example.fcc.agent.DeepSeekPublicActivityCarry
import org.junit.Assert.*
import org.junit.Test

class DeepSeekPublicActivityCarryTest {
    @Test fun unfinishedTitleIsReboundAfterValidToolInSameRun() {
        val state = DeepSeekPublicActivityCarry()
        val steps = mutableListOf(AgentStepRecord(title = "Localizando o importador", toolName = "progress_note"))
        val id = steps.single().id
        assertTrue(state.hold(id, isDeepSeek = true, completeToolBoundary = true))
        assertEquals(id, state.start(isDeepSeek = true, steps))
        assertEquals(AgentStepStatus.RUNNING, steps.single().status)
        assertNull(state.start(isDeepSeek = true, steps))
    }

    @Test fun providerChangeClosesTitleAndClosedOrFailedTitleCannotReturn() {
        val state = DeepSeekPublicActivityCarry()
        val steps = mutableListOf(AgentStepRecord(title = "Investigando", toolName = "progress_note"))
        val id = steps.single().id
        assertFalse(state.hold(id, isDeepSeek = true, completeToolBoundary = false))
        assertNull(state.start(isDeepSeek = true, steps))
        assertTrue(state.hold(id, isDeepSeek = true, completeToolBoundary = true))
        assertNull(state.start(isDeepSeek = false, steps))
        assertEquals(AgentStepStatus.DONE, steps.single().status)
        assertTrue(state.hold(id, isDeepSeek = true, completeToolBoundary = true))
        assertNull(state.start(isDeepSeek = true, steps))
        assertFalse(state.hold(null, isDeepSeek = true, completeToolBoundary = true))
    }
}
