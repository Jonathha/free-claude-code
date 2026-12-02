package com.example.fcc.terminal

import java.util.UUID

internal fun TerminalEngine.createInitialSession(number: Int): TerminalSession {
        val home = assetExtractor.workspaceDir.absolutePath
        return TerminalSession(
            id = UUID.randomUUID().toString().take(8),
            title = "tty$number",
            cwd = home,
            lines = listOf(
                nextLine("Free Claude Code Android Terminal (session tty$number)", TerminalLineKind.INFO),
                nextLine("Type 'help' for FCC commands (fcc-server, fcc-claude, fcc-codex, fcc-doctor, shizuku <cmd>).", TerminalLineKind.INFO),
            ),
        )
    }

internal fun TerminalEngine.nextLine(text: String, kind: TerminalLineKind = TerminalLineKind.OUTPUT): TerminalLine =
        TerminalLine(id = lineCounter++, text = text, kind = kind)
