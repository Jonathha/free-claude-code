package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull

import com.example.fcc.agent.PreviewArtifactRecord
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.File
import java.util.UUID

internal fun previewFailure(reason: String, output: String, title: String = "Prévia inválida"): ToolExecutionResult {
    com.example.fcc.diagnostics.DiagnosticLog.record("WARN", "Prévia",
        "Publicação rejeitada | motivo=$reason | LocalTool_PublishPreview.kt:previewFailure")
    return ToolExecutionResult(false, output, stepTitle = title)
}

internal fun LocalToolExecutor.executePublishPreview(args: JsonObject): ToolExecutionResult {
        val title = args["title"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
            .ifBlank { "Prévia" }
        val html = args["html"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
        val path = args["path"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
        if (path.isNotEmpty()) {
            fun hasValue(name: String): Boolean = args[name]?.let {
                it != JsonNull && !(it is JsonPrimitive && it.isString && it.content.isBlank())
            } == true
            if (hasValue("html") || hasValue("filename"))
                return previewFailure("ARGUMENTOS_CONFLITANTES", "Use somente title e path para publicar um arquivo existente, ou title e html com filename opcional para criar uma prévia.")
            return publishExistingPreview(title, path)
        }
        if (html.isBlank()) {
            return previewFailure("HTML_AUSENTE", "Erro de validação: 'html' não pode estar vazio.")
        }
        val rawName = args["filename"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
            .ifBlank { "preview_${UUID.randomUUID().toString().take(8)}.html" }
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val safeName = if (rawName.endsWith(".html", ignoreCase = true)) rawName else "$rawName.html"

        val previewDir = File(terminalBridge.workspaceDir, "previews").apply { mkdirs() }
        val outFile = File(previewDir, safeName)
        if (!terminalBridge.allowsWorkspacePath(outFile) || terminalBridge.isSensitivePath(outFile)) {
            return previewFailure("CAMINHO_INVALIDO", "Caminho da prévia inválido.")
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
            previewFailure("GRAVACAO_${err.javaClass.simpleName}", "Falha ao salvar prévia: ${err.message}", "Erro ao publicar prévia")
        }
    }
