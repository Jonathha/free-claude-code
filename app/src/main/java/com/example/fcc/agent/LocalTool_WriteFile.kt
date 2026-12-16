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
            val diff = synchronized(fileReadVersions) {
                val before = if (target.exists()) {
                    require(target.isFile && target.length() <= MAX_EDITABLE_FILE_BYTES) { "Arquivo existente inválido ou muito grande." }
                    target.readBytes().also { fileReadVersions.requireCurrent(target, it, complete = true) }
                } else null
                val bytes = content.toByteArray(Charsets.UTF_8)
                require(bytes.size <= MAX_EDITABLE_FILE_BYTES) { "Conteúdo acima do limite de escrita de 2 MB." }
                val changes = if (bytes.size <= 512 * 1024) buildFileDiff(target.absolutePath,
                    before?.let(::decodeEditableText).orEmpty(), content) else null
                replaceWorkspaceBytes(target, bytes, before)
                fileReadVersions.record(target, bytes, true)
                changes
            }
            val bytes = target.length()
            ToolExecutionResult(
                ok = true,
                output = "Arquivo gravado com sucesso: ${target.absolutePath} ($bytes bytes).",
                stepTitle = "Arquivo salvo",
                stepDetail = "${target.name} ($bytes B)",
                fileDiff = diff,
            )
        }.getOrElse { err ->
            ToolExecutionResult(
                ok = false,
                output = "Falha ao gravar arquivo: ${err.message}",
                stepTitle = "Erro ao salvar arquivo",
            )
        }
    }
