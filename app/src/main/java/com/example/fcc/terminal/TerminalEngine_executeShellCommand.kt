package com.example.fcc.terminal

internal suspend fun TerminalEngine.executeShellCommand(sessionId: String, cmdLine: String) {
    val parts = tokenizeCommand(cmdLine)
    if (parts.isEmpty()) return
    val bin = parts.first()
    val args = parts.drop(1)
    if (launchAgentCommand(sessionId, bin, args)) return
    if (executeFileShellCommand(sessionId, bin, args)) return
    executeShellBuiltIn(sessionId, bin, args, cmdLine)
}
