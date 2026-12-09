package com.example.fcc.agent

import kotlinx.serialization.json.*
import java.net.URI

internal suspend fun LocalToolExecutor.executeGitClone(args: JsonObject): ToolExecutionResult {
    fun value(key: String) = (args[key] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
    val url = value("url")
    val rawPath = value("path")
    val uri = runCatching { URI(url) }.getOrNull()
    if (uri == null || uri.scheme != "https" || uri.host.isNullOrBlank() ||
        uri.userInfo != null || uri.query != null || uri.fragment != null ||
        uri.port !in listOf(-1, 443) || rawPath.isBlank()) {
        return ToolExecutionResult(false, "Informe URL HTTPS pública e caminho novo.", stepTitle = "Clone inválido")
    }
    val target = resolveWritableWorkspacePath(rawPath)
    if (target == null || target.exists() || !isWithinWorkspace(terminalBridge.workspaceDir, target)) {
        return ToolExecutionResult(false, "Destino existente ou fora do workspace.", stepTitle = "Destino inválido")
    }
    val capabilities = terminalBridge.probeCapabilities()
    if ("git" !in capabilities.availableBinaries) {
        return ToolExecutionResult(false, "Git não está instalado neste ambiente Android. fetch_url não clona repositórios; use outra etapa independente ou informe a limitação.", stepTitle = "Git indisponível")
    }
    val command = "GIT_TERMINAL_PROMPT=0 git -c credential.helper= -c core.hooksPath=/dev/null -c protocol.file.allow=never " +
        "-c protocol.ext.allow=never clone --no-recurse-submodules -- " + shellArg(url) + " " + shellArg(target.path)
    val result = executeTerminal(buildJsonObject {
        put("command", command)
        put("description", "Clonar repositório")
        put("timeout_ms", 600_000)
    })
    if (!result.ok) return if (target.exists()) result.copy(
        output = result.output + "\nO destino permaneceu após a falha. Preserve seu conteúdo; para tentar novamente, escolha um caminho novo e inexistente.",
    ) else result
    val verified = target.isDirectory && java.io.File(target, ".git").isDirectory
    return result.copy(ok = verified, isError = !verified,
        stepTitle = if (verified) "Repositório clonado" else "Clone não confirmado")
}

private fun shellArg(value: String) = "'" + value.replace("'", "'\\''") + "'"
