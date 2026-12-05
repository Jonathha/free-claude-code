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

    @Test fun deepSeekKeepsSpecificCauseWithoutProviderPayload() {
        assertEquals("Campo de mensagem ausente ou ambíguo",
            diagnosticCategory("DeepSeek Web: campo de mensagem ausente ou ambíguo.", "DeepSeek-Web"))
        assertEquals("HTTP 502 | Conteúdo ou botão de envio não confirmado",
            diagnosticCategory("deepseek_web/deepseek-chat HTTP 502: DeepSeek Web: conteúdo ou botão de envio não confirmado. secret_token=private-value", "Proxy"))
        assertEquals("Modo Search não confirmado (controle ausente)",
            diagnosticCategory("Não foi possível confirmar o modo Search desativado (missing).", "DeepSeek-Web"))
        assertEquals("Resposta HTML inesperada",
            diagnosticCategory("DeepSeek Web retornou uma página HTML em vez da resposta esperada.", "DeepSeek-Web"))
        assertEquals("HTTP 401 | Sessão exige autenticação",
            diagnosticCategory("deepseek_web/deepseek-chat HTTP 401: Sessão DeepSeek Web expirada.", "Proxy"))
        assertNull(diagnosticCategory("token=private-value", "DeepSeek-Web"))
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
