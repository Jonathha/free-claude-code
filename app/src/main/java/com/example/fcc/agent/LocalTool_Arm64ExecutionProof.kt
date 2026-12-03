package com.example.fcc.agent

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal suspend fun LocalToolExecutor.executeArm64BinaryExecutionProof(): ToolExecutionResult {
    if (runCatching { secretBroker.hasStoredSecrets() }.getOrDefault(true)) {
        return ToolExecutionResult(
            ok = false,
            output = "Prova bloqueada enquanto houver credenciais salvas; o binário executaria com o mesmo UID do app.",
            stepTitle = "Prova ARM64 bloqueada por segurança",
        )
    }
    val result = terminalBridge.verifyArm64BinaryExecution()
    val succeeded = result.exitCode == 0 &&
        result.stdout == "FCC_ARM64_EXEC_OK" &&
        result.sourceSha256.isNotBlank() &&
        result.sourceSha256 == result.copiedSha256
    val output = buildJsonObject {
        put("exit_code", result.exitCode)
        put("stdout", result.stdout)
        put("stderr", result.stderr)
        put("binary_path", result.binaryPath)
        put("source_sha256", result.sourceSha256)
        put("copied_sha256", result.copiedSha256)
        put("blocked_by_policy", result.blockedByPolicy)
    }
    val digestLabel = result.copiedSha256.takeIf { it.isNotBlank() }?.let { " • SHA-256 $it" }.orEmpty()
    return ToolExecutionResult(
        ok = succeeded,
        output = output.toString(),
        stepTitle = if (succeeded) "Prova ARM64 concluída" else "Falha na prova ARM64",
        stepDetail = if (succeeded) "${result.stdout}$digestLabel" else result.stderr,
    )
}
