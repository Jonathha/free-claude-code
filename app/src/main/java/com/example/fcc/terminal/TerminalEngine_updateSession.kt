package com.example.fcc.terminal


internal fun TerminalEngine.updateSession(sessionId: String, transform: (TerminalSession) -> TerminalSession) {
        _sessions.value = _sessions.value.map { if (it.id == sessionId) transform(it) else it }
    }
