package com.example.fcc.terminal

import java.io.File

internal fun TerminalEngine.executeFileShellCommand(sessionId: String, bin: String, args: List<String>): Boolean {
    when (bin) {
        "pwd" -> appendLine(sessionId, _sessions.value.firstOrNull { it.id == sessionId }?.cwd.orEmpty())
        "cd" -> {
            val session = _sessions.value.firstOrNull { it.id == sessionId } ?: return true
            val target = args.firstOrNull() ?: assetExtractor.workspaceDir.absolutePath
            val resolved = if (target.startsWith("/")) File(target) else File(session.cwd, target).canonicalFile
            if (resolved.isDirectory) updateSession(sessionId) { it.copy(cwd = resolved.absolutePath) }
            else appendLine(sessionId, "cd: no such directory: ${resolved.absolutePath}", TerminalLineKind.ERROR)
        }
        "ls" -> {
            val session = _sessions.value.firstOrNull { it.id == sessionId } ?: return true
            val dir = args.firstOrNull()?.let { if (it.startsWith("/")) File(it) else File(session.cwd, it) }
                ?: File(session.cwd)
            val list = dir.listFiles()?.sortedBy { it.name }
            if (list == null) appendLine(sessionId, "ls: cannot access ${dir.absolutePath}", TerminalLineKind.ERROR)
            else appendLine(
                sessionId,
                list.joinToString("\n") { f -> if (f.isDirectory) "${f.name}/" else "${f.name} (${f.length()} B)" }
                    .ifBlank { "(empty)" },
            )
        }
        "cat" -> {
            val session = _sessions.value.firstOrNull { it.id == sessionId } ?: return true
            val target = args.firstOrNull()
            if (target == null) appendLine(sessionId, "Usage: cat <file>", TerminalLineKind.ERROR)
            else {
                val file = if (target.startsWith("/")) File(target) else File(session.cwd, target)
                if (file.isFile) appendLine(sessionId, file.reader().use { reader ->
                    val chars = CharArray(8000)
                    var used = 0
                    while (used < chars.size) {
                        val n = reader.read(chars, used, chars.size - used)
                        if (n < 0) break
                        used += n
                    }
                    String(chars, 0, used)
                })
                else appendLine(sessionId, "cat: file not found: ${file.absolutePath}", TerminalLineKind.ERROR)
            }
        }
        else -> return false
    }
    return true
}
