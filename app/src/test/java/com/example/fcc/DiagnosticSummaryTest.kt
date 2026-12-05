package com.example.fcc

import com.example.fcc.diagnostics.diagnosticCategory
import com.example.fcc.diagnostics.exceptionSummary
import org.junit.Assert.*
import org.junit.Test

class DiagnosticSummaryTest {
    @Test fun providerPayloadIsNotPersisted() {
        assertNull(diagnosticCategory("secret_token=private-value"))
        assertEquals("HTTP 429", diagnosticCategory("HTTP 429 authorization=private-value"))
    }

    @Test fun crashSummaryKeepsTypeAndFramesWithoutMessage() {
        val failure = IllegalStateException("private-value", IllegalArgumentException("hidden"))
        val summary = exceptionSummary(failure)
        assertTrue(summary.contains("IllegalStateException"))
        assertTrue(summary.contains("IllegalArgumentException"))
        assertFalse(summary.contains("private-value"))
        assertFalse(summary.contains("hidden"))
    }
}
