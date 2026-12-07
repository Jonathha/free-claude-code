package com.example.fcc.agent

internal fun LocalToolExecutor.publishExistingPreview(title: String, path: String): ToolExecutionResult {
    val file = resolveReadablePath(path)
    if (file == null || !isWithinWorkspace(terminalBridge.workspaceDir, file) ||
        !file.isFile || !file.extension.equals("html", ignoreCase = true))
        return ToolExecutionResult(false, "Informe um arquivo HTML existente no workspace.", stepTitle = "Prévia inválida")
    return runCatching {
        require(file.length() <= MAX_EDITABLE_FILE_BYTES) { "Prévia acima do limite de 2 MB." }
        val html = decodeEditableText(file.readBytes())
        require(html.isNotBlank()) { "Arquivo HTML vazio." }
        ToolExecutionResult(true, "Prévia '$title' publicada a partir do arquivo existente: ${file.absolutePath}.",
            stepTitle = "Publicou $title", stepDetail = file.name,
            previewArtifact = PreviewArtifactRecord(title = title, filePath = file.absolutePath, htmlContent = html))
    }.getOrElse { ToolExecutionResult(false, it.message ?: "Falha ao abrir HTML.", stepTitle = "Prévia inválida") }
}
