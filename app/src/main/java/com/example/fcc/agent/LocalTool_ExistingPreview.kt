package com.example.fcc.agent

internal fun LocalToolExecutor.publishExistingPreview(title: String, path: String): ToolExecutionResult {
    val file = resolveReadablePath(path)
    if (file == null || !isWithinWorkspace(terminalBridge.workspaceDir, file))
        return previewFailure("CAMINHO_INVALIDO", "Informe um arquivo HTML existente no workspace.")
    if (!file.isFile)
        return previewFailure("ARQUIVO_INDISPONIVEL", "O arquivo HTML informado não existe ou não é um arquivo.")
    if (!file.extension.equals("html", ignoreCase = true))
        return previewFailure("EXTENSAO_INVALIDA", "Informe um arquivo com extensão .html.")
    return runCatching {
        if (file.length() > MAX_EDITABLE_FILE_BYTES)
            return previewFailure("LIMITE_DE_TAMANHO", "Prévia acima do limite de 2 MB.")
        val html = decodeEditableText(file.readBytes())
        if (html.isBlank()) return previewFailure("HTML_VAZIO", "Arquivo HTML vazio.")
        ToolExecutionResult(true, "Prévia '$title' publicada a partir do arquivo existente: ${file.absolutePath}.",
            stepTitle = "Publicou $title", stepDetail = file.name,
            previewArtifact = PreviewArtifactRecord(title = title, filePath = file.absolutePath, htmlContent = html))
    }.getOrElse { previewFailure("LEITURA_${it.javaClass.simpleName}", it.message ?: "Falha ao abrir HTML.") }
}
