package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.contentOrNull

internal fun LocalToolExecutor.executeReadFile(args: JsonObject): ToolExecutionResult {
    val rawPath = args["path"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
    if (rawPath.isEmpty()) {
        return ToolExecutionResult(false, "Erro de validação: argumento 'path' é obrigatório.", stepTitle = "Caminho ausente")
    }
    val file = resolveReadablePath(rawPath)
    if (file == null || !file.isFile) {
        return ToolExecutionResult(false, "Arquivo não encontrado ou restrito: $rawPath", stepTitle = "Arquivo não encontrado")
    }
    if (file.length() > MAX_READ_FILE_BYTES) {
        return ToolExecutionResult(false, "Arquivo acima do limite de leitura de 8 MB.", stepTitle = "Arquivo muito grande")
    }
    if ("start_char" in args) {
        val start = args["start_char"]?.jsonPrimitiveOrNull()?.intOrNull
        if (start == null || start < 0 || "start_line" in args || "end_line" in args)
            return ToolExecutionResult(false, "Use start_char >= 0 sem start_line/end_line.", stepTitle = "Argumentos inválidos")
        return readAgentCharWindow(file, start)
    }
    val startLine = (args["start_line"]?.jsonPrimitiveOrNull()?.intOrNull ?: 1).coerceAtLeast(1)
    val defaultEnd = (startLine.toLong() + 249).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    val endLine = (args["end_line"]?.jsonPrimitiveOrNull()?.intOrNull ?: defaultEnd).coerceAtLeast(startLine)
    return runCatching {
        val read = readAgentFilePage(file, startLine, endLine, MAX_READ_FILE_BYTES.toLong())
        val page = read.page
        fileReadVersions.recordReadDigest(file, read.hash, startLine, page.lastFullLine, page.totalLines)
        val first = if (page.lastFullLine < startLine) 0 else startLine
        val out = buildString {
            appendLine("Arquivo: ${file.absolutePath} (linhas $first..${if (first == 0) 0 else page.lastFullLine} de ${page.totalLines})")
            append(page.body)
            if (page.longLine) appendLine("[Linha ${page.lastFullLine + 1} excede o limite de saída. Use read_file com start_char=${read.longLineOffset ?: 0} e siga next_start_char para ler e editar trechos exatos; nenhuma linha omitida foi registrada como lida.]")
            else if (page.lastFullLine < page.totalLines && startLine <= page.totalLines)
                appendLine("[Continue em start_line=${page.lastFullLine + 1}.]")
        }
        ToolExecutionResult(true, out, stepTitle = "Arquivo lido", stepDetail = file.name)
    }.getOrElse { ToolExecutionResult(false, it.message ?: "Falha ao ler arquivo.", stepTitle = "Falha ao ler arquivo") }
}
