package com.example.fcc.agent

internal fun appendCompletedFallback(state: AgentRunState) {
    if (state.visibleText.isBlank() && state.previews.isNotEmpty()) {
        state.visibleText.append("Prévia criada e disponível para visualização.")
    } else if (state.visibleText.isBlank()) {
        state.visibleText.append("(Sem conteúdo retornado)")
    }
}

internal fun appendMaxTurnsFallback(state: AgentRunState) {
    if (state.visibleText.isBlank()) {
        state.visibleText.append("O limite de etapas foi atingido; o trabalho pode estar incompleto.")
    }
}
