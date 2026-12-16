package com.example.fcc.agent

import android.content.Context
import java.io.File

internal class AgentTerminalPolicy(private val context: Context) {
    private val protectedSecretDirectory = context.noBackupFilesDir.absolutePath
        .trimEnd(File.separatorChar)
        .lowercase()
    private val secretVaultFile = File(context.noBackupFilesDir, "fcc_secret_vault.bin")
    private val secretVaultTemporaryFile = File(context.noBackupFilesDir, "fcc_secret_vault.bin.tmp")
    val secretVaultArtifactsPresent: Boolean
        get() = secretVaultFile.exists() || secretVaultTemporaryFile.exists()

    fun isSensitivePath(file: File): Boolean {
        val path = runCatching { file.canonicalPath }.getOrElse { file.absolutePath }.lowercase()
        return path == protectedSecretDirectory ||
            path.startsWith("$protectedSecretDirectory/") ||
            path.contains("fcc_secret_vault") ||
            SENSITIVE_PATH_TOKENS.any { path.contains(it) }
    }

    fun checkCommandPolicy(cmd: String): String? {
        val lower = cmd.lowercase()
        for ((pattern, reason) in BLOCKED_COMMAND_PATTERNS) {
            if (pattern.containsMatchIn(lower)) {
                return "Operação bloqueada pela política de segurança local: $reason"
            }
        }
        if (
            lower.contains(protectedSecretDirectory) ||
            lower.contains(context.noBackupFilesDir.name.lowercase()) ||
            lower.contains("fcc_secret_vault") ||
            SENSITIVE_PATH_TOKENS.any { lower.contains(it) }
        ) {
            return "Acesso bloqueado: arquivos internos do cofre de credenciais não podem ser lidos ou alterados pelo agente."
        }
        return null
    }

    private companion object {
        private val SENSITIVE_PATH_TOKENS = emptyList<String>()
        private val BLOCKED_COMMAND_PATTERNS = emptyList<Pair<Regex, String>>()
    }
}
