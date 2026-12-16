package com.example.fcc

import com.example.fcc.ui.screens.isWebAccountConnectionError
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebAccountErrorActionTest {
    @Test fun reconnectActionAppearsOnlyForKnownWebAccountErrors() {
        assertTrue(isWebAccountConnectionError("Sessão ChatGPT exige autenticação. Unauthorized."))
        assertTrue(isWebAccountConnectionError("Conta DeepSeek Web não conectada."))
        assertTrue(isWebAccountConnectionError("Sessão DeepSeek Web expirada. Conecte novamente."))
        assertTrue(isWebAccountConnectionError("Missing credential for openai. Configure an API key in Providers."))
        assertFalse(isWebAccountConnectionError("A memória compactada ainda excede o limite ou não reduz o contexto."))
        assertFalse(isWebAccountConnectionError("Unauthorized: invalid or missing proxy auth token"))
        assertFalse(isWebAccountConnectionError("Missing credential for openai_api. Configure an API key in Providers."))
    }
}
