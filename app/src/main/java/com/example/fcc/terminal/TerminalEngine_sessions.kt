package com.example.fcc.terminal

import kotlinx.coroutines.launch

internal fun TerminalEngine.newSessionImpl() {
        val nextNum = _sessions.value.size + 1
        val created = createInitialSession(nextNum)
        _sessions.value = _sessions.value + created
        _activeSessionId.value = created.id
    }

internal fun TerminalEngine.selectSessionImpl(sessionId: String) {
        if (_sessions.value.any { it.id == sessionId }) {
            _activeSessionId.value = sessionId
        }
    }

internal fun TerminalEngine.closeSessionImpl(sessionId: String) {
        val list = _sessions.value
        if (list.size <= 1) {
            // Clear instead of killing last session — never closes app or proxy!
            updateSession(sessionId) { s ->
                s.copy(
                    activeAgent = null,
                    agentConversation = emptyList(),
                    lines = listOf(nextLine("Session reset. Proxy continues running in background.", TerminalLineKind.INFO)),
                )
            }
            return
        }
        val filtered = list.filterNot { it.id == sessionId }
        _sessions.value = filtered
        if (_activeSessionId.value == sessionId) {
            _activeSessionId.value = filtered.last().id
        }
    }

internal fun TerminalEngine.clearActiveSessionImpl() {
        val id = _activeSessionId.value
        updateSession(id) { it.copy(lines = emptyList()) }
    }

internal fun TerminalEngine.submitInputImpl(rawInput: String) {
        val sessionId = _activeSessionId.value
        val session = _sessions.value.firstOrNull { it.id == sessionId } ?: return
        val cmd = rawInput.trimEnd('\n', '\r')
        if (cmd.isBlank()) return

        val promptPrefix = session.activeAgent?.let { "[${it.command}]> " } ?: "$ "
        appendLine(sessionId, "$promptPrefix$cmd", TerminalLineKind.COMMAND)
        updateSession(sessionId) { s ->
            val nextHist = (s.history + cmd).takeLast(100)
            s.copy(history = nextHist)
        }

        if (session.activeAgent != null) {
            handleAgentReplInput(sessionId, cmd.trim())
            return
        }

        scope.launch {
            executeShellCommand(sessionId, cmd.trim())
        }
    }
