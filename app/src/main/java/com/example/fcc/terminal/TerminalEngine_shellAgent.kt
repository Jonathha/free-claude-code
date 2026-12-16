package com.example.fcc.terminal

internal fun TerminalEngine.launchAgentCommand(sessionId: String, bin: String, args: List<String>): Boolean {
    val agent = TerminalEngine.AGENT_CLI_SPECS[bin] ?: return false
    val modelArgIdx = args.indexOfFirst { it == "--model" || it == "-m" }
    val modelArg = if (modelArgIdx >= 0 && modelArgIdx + 1 < args.size) args[modelArgIdx + 1] else null
    if (!proxyServer.isRunning()) onStartServerService()
    val cfg = configStore.current()
    val activeModel = modelArg ?: cfg.model
    updateSession(sessionId) {
        it.copy(activeAgent = agent, agentModelOverride = modelArg, agentConversation = emptyList())
    }
    appendLine(
        sessionId,
        "Launched ${agent.displayName} ($bin)\nEndpoint: http://127.0.0.1:${cfg.port}${agent.wireEndpoint}\nModel: $activeModel\nType a message or /model, /effort, /status, /clear, /exit",
        TerminalLineKind.INFO,
    )
    return true
}
