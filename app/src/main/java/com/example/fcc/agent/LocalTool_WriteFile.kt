package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import java.io.File

internal fun LocalToolExecutor.executeWriteFile(args: JsonObject): ToolExecutionResult {
        val rawPath = args["path"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
        val content = args["content"]?.jsonPrimitiveOrNull()?.contentOrNull
        if (rawPath.isEmpty() || content == null) {
            return ToolExecutionResult(false, "Erro de validação: 'path' e 'content' são obrigatórios.", stepTitle = "Argumentos inválidos")
        }
        val target = resolveWritableWorkspacePath(rawPath)
            ?: return ToolExecutionResult(
                ok = false,
                output = "Caminho de escrita inválido: $rawPath",
                stepTitle = "Caminho inválido",
            )

        return runCatching {
            synchronized(fileReadVersions) {
                val before = if (target.exists()) {
                    require(target.isFile && target.length() <= 512 * 1024) { "Arquivo existente inválido ou muito grande." }
                    target.readBytes().also { fileReadVersions.requireCurrent(target, it, complete = true) }
                } else null
                val bytes = content.toByteArray(Charsets.UTF_8)
                replaceWorkspaceBytes(target, bytes, before)
                fileReadVersions.record(target, bytes, true)
            }
            val bytes = target.length()
            ToolExecutionResult(
                ok = true,
                output = "Arquivo gravado com sucesso: ${target.absolutePath} ($bytes bytes).",
                stepTitle = "Arquivo salvo",
                stepDetail = "${target.name} ($bytes B)",
            )
        }.getOrElse { err ->
            ToolExecutionResult(
                ok = false,
                output = "Falha ao gravar arquivo: ${err.message}",
                stepTitle = "Erro ao salvar arquivo",
            )
        }
    }
