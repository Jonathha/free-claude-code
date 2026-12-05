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
                output = "Terminal indisponível enquanto houver credenciais salvas. O terminal atual executa com o mesmo UID do app e não oferece isolamento suficiente. Use fetch_url com placeholders autorizados ou remova as credenciais antes de voltar a usar o terminal.",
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
            put("used_shizuku", res.usedShizuku)
            if (res.uid != null) put("uid", res.uid)
            put("timed_out", res.timedOut)
            put("stdout", res.stdout)
            put("stderr", res.stderr)
        }
        val ok = res.exitCode == 0 && !res.blockedByPolicy
        return ToolExecutionResult(
            ok = ok,
            output = payload.toString(),
            isError = !ok,
            stepTitle = if (description.isBlank()) {
                if (ok) "Comando concluído" else "Comando retornou código ${res.exitCode}"
            } else if (ok) description else "Falhou: $description",
            stepDetail = cmd.lineSequence().firstOrNull().orEmpty().take(60),
        )
    }
