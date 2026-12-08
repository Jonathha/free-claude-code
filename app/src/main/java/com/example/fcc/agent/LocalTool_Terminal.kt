package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

internal suspend fun LocalToolExecutor.executeTerminal(args: JsonObject): ToolExecutionResult {
        val cmd = args["command"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
        if (cmd.isEmpty()) {
            return ToolExecutionResult(
                ok = false,
                output = "Erro de validação: argumento obrigatório 'command' está vazio.",
                stepTitle = "Comando inválido",
            )
        }
        val cwd = args["cwd"]?.jsonPrimitiveOrNull()?.contentOrNull
        val useShizuku = args["use_shizuku"]?.jsonPrimitiveOrNull()?.booleanOrNull ?: false
        val timeoutMs = args["timeout_ms"]?.jsonPrimitiveOrNull()?.longOrNull ?: 120_000L

        val description = args["description"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim()?.take(160).orEmpty()

        val hasStoredSecrets = runCatching { secretBroker.hasStoredSecrets() }.getOrDefault(true)
        if (hasStoredSecrets) {
            return ToolExecutionResult(
                ok = false,
                output = "O executor de terminal não está disponível nesta sessão. Use as ferramentas de arquivo ou de rede quando forem adequadas.",
                stepTitle = "Terminal bloqueado por segurança",
            )
        }

        val res = terminalBridge.executeCommand(
            command = cmd,
            cwdOverride = cwd,
            useShizuku = useShizuku,
            timeoutMs = timeoutMs,
        )
        val payload = buildJsonObject {
            put("exit_code", res.exitCode)
            put("cwd", res.cwd)
            put("workspace_path", terminalBridge.workspaceDir.absolutePath)
            put("current_working_dir", terminalBridge.currentWorkingDirectory())
            put("used_shizuku", res.usedShizuku)
            if (res.uid != null) put("uid", res.uid)
            put("timed_out", res.timedOut)
            put("output_complete", res.outputComplete)
            put("stdout", res.stdout)
            put("stderr", res.stderr)
        }
        val ok = res.exitCode == 0 && !res.blockedByPolicy && !res.timedOut && res.outputComplete
        return ToolExecutionResult(
            ok = ok,
            output = payload.toString(),
            isError = !ok,
            stepTitle = if (description.isBlank()) {
                if (ok) "Comando concluído" else if (!res.outputComplete) "Saída do comando incompleta" else "Comando retornou código ${res.exitCode}"
            } else if (ok) description else "Falhou: $description",
            stepDetail = cmd.lineSequence().firstOrNull().orEmpty().take(60),
        )
    }
