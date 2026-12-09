package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull

import com.example.fcc.agent.PreviewArtifactRecord
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.contentOrNull
import java.io.File
import java.util.UUID

internal fun LocalToolExecutor.executePublishPreview(args: JsonObject): ToolExecutionResult {
        val title = args["title"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
            .ifBlank { "Prévia" }
        val html = args["html"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
        val path = args["path"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
        if (path.isNotEmpty()) {
            if (args["html"]?.let { it != JsonNull } == true || args["filename"]?.let { it != JsonNull } == true)
                return ToolExecutionResult(false, "Use somente title e path para publicar um arquivo existente, ou title e html com filename opcional para criar uma prévia.", stepTitle = "Prévia inválida")
            return publishExistingPreview(title, path)
        }
        if (html.isBlank()) {
            return ToolExecutionResult(false, "Erro de validação: 'html' não pode estar vazio.", stepTitle = "Prévia inválida")
        }
        val rawName = args["filename"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
            .ifBlank { "preview_${UUID.randomUUID().toString().take(8)}.html" }
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val safeName = if (rawName.endsWith(".html", ignoreCase = true)) rawName else "$rawName.html"

        val previewDir = File(terminalBridge.workspaceDir, "previews").apply { mkdirs() }
        val outFile = File(previewDir, safeName)
        if (!terminalBridge.allowsWorkspacePath(outFile) || terminalBridge.isSensitivePath(outFile)) {
            return ToolExecutionResult(false, "Caminho da prévia inválido.", stepTitle = "Prévia inválida")
        }
        return runCatching {
            synchronized(fileReadVersions) {
                outFile.writeText(html, Charsets.UTF_8)
                if (outFile.length() <= MAX_EDITABLE_FILE_BYTES)
                    fileReadVersions.record(outFile, html.toByteArray(Charsets.UTF_8), true)
            }
            val artifact = PreviewArtifactRecord(
                title = title,
                filePath = outFile.absolutePath,
                htmlContent = html,
            )
            ToolExecutionResult(
                ok = true,
                output = "Prévia '$title' publicada com sucesso em ${outFile.absolutePath} (${outFile.length()} bytes). O cartão será exibido quando a resposta for concluída.",
                stepTitle = "Publicou $title",
                stepDetail = safeName,
                previewArtifact = artifact,
            )
        }.getOrElse { err ->
            ToolExecutionResult(
                ok = false,
                output = "Falha ao salvar prévia: ${err.message}",
                stepTitle = "Erro ao publicar prévia",
            )
        }
    }
