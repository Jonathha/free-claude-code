package com.example.fcc.terminal


internal fun TerminalEngine.appendLine(sessionId: String, text: String, kind: TerminalLineKind = TerminalLineKind.OUTPUT) {
        updateSession(sessionId) { s ->
            s.copy(lines = (s.lines + nextLine(text, kind)).takeLast(500))
        }
    }
