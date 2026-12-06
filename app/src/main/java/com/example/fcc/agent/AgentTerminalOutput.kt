package com.example.fcc.agent

internal const val AGENT_TERMINAL_MAX_OUTPUT_CHARS = 14_000

internal fun truncateAgentTerminalOutput(raw: String): String {
    val clean = raw.trimEnd()
    if (clean.length <= AGENT_TERMINAL_MAX_OUTPUT_CHARS) return clean
    return clean.take(AGENT_TERMINAL_MAX_OUTPUT_CHARS) + "\n... [saída truncada em $AGENT_TERMINAL_MAX_OUTPUT_CHARS caracteres]"
}
