package com.example.fcc

import com.example.fcc.agent.StreamTurnOutcome
import com.example.fcc.agent.contextLimitRetryTarget
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelFallbackEntry
import com.example.fcc.proxy.DispatchFailure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContextFallbackRecoveryTest {
    private val cfg = FccConfig(
        model = "openai/gpt-6.2",
        modelFallbacks = listOf(ModelFallbackEntry(model = "deepseek_web/deepseek-chat")),
    )
    private val route = cfg.resolveRoute(cfg.model)

    @Test fun earlierOverflowSurvivesUnrelatedFinalFailure() {
        val failure = DispatchFailure(502, "")
        failure.recordContextRejection(route.primary.fullRef, "context_length_exceeded")
        failure.status = 401
        failure.message = "Missing credential"
        failure.recordContextRejection(route.fallbacks.single().fullRef, failure.message)
        val outcome = StreamTurnOutcome("", "", emptyList(), "error", failure.message,
            contextLimitTargetRef = failure.contextLimitTargetRef)
        assertEquals(route.primary, contextLimitRetryTarget(route, outcome))
    }

    @Test fun unrelatedFailureDoesNotCompactAndFinalRejectingTargetWins() {
        val fallback = route.fallbacks.single()
        val outcome = StreamTurnOutcome("", "", emptyList(), "error", "Rate limit", targetRef = fallback.fullRef)
        assertNull(contextLimitRetryTarget(route, outcome))
        assertEquals(fallback, contextLimitRetryTarget(route, outcome.copy(
            errorMessage = "context_length_exceeded",
            contextLimitTargetRef = route.primary.fullRef,
        )))
    }
}
