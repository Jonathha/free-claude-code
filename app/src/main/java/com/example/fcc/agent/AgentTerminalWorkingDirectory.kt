package com.example.fcc.agent

import java.io.File
import java.util.concurrent.atomic.AtomicReference

internal class AgentTerminalWorkingDirectory(
    private val workspaceDir: File,
    private val workspaceStateFile: File?,
) {
    private val cwdRef = AtomicReference(restoreWorkspaceCwd(workspaceDir, workspaceStateFile))

    fun currentWorkingDirectory(): String {
        val cur = File(cwdRef.get())
        if (!cur.exists() || !cur.isDirectory || !allowsWorkspacePath(cur)) {
            workspaceDir.mkdirs()
            setWorkingDirectory(workspaceDir)
        }
        return cwdRef.get()
    }

    fun resetWorkingDirectory() {
        workspaceDir.mkdirs()
        setWorkingDirectory(workspaceDir)
    }

    fun allowsWorkspacePath(file: File): Boolean =
        workspaceStateFile == null || isWithinWorkspace(workspaceDir, file)

    fun setWorkingDirectory(file: File) {
        cwdRef.set(file.absolutePath)
        persistWorkspaceCwd(workspaceStateFile, file)
    }

    fun resolveWorkingDirectory(override: String?, isSensitivePath: (File) -> Boolean): File? {
        val base = File(currentWorkingDirectory())
        val resolved = if (override.isNullOrBlank()) base else resolveCandidateDir(base, override)
        if (resolved == null || !resolved.exists() || !resolved.isDirectory) return null
        if (isSensitivePath(resolved) || !allowsWorkspacePath(resolved)) return null
        return resolved
    }

    fun resolveCandidateDir(base: File, rawPath: String): File? {
        val expanded = if (rawPath == "~" || rawPath.startsWith("~/")) {
            workspaceDir.absolutePath + rawPath.removePrefix("~")
        } else {
            rawPath
        }
        val f = if (expanded.startsWith("/")) File(expanded) else File(base, expanded)
        return runCatching { f.canonicalFile }.getOrNull()
    }

    fun parsePureCd(command: String): String? {
        if (!command.startsWith("cd")) return null
        if (command == "cd") return workspaceDir.absolutePath
        if (!command.startsWith("cd ")) return null
        val arg = command.removePrefix("cd").trim()
        if (arg.contains("&&") || arg.contains(";") || arg.contains("|")) return null
        return arg.trim('"', '\'')
    }
}
