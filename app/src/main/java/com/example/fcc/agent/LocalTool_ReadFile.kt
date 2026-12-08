package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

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
    // Some providers serialize omitted optional arguments as JSON null.
    fun supplied(key: String) = args[key]?.takeUnless { it == JsonNull }
    fun integer(key: String) = supplied(key)?.jsonPrimitiveOrNull()?.intOrNull
    fun invalid(reason: String): ToolExecutionResult {
        val example = JsonObject(mapOf("path" to JsonPrimitive(rawPath)))
        return ToolExecutionResult(false, "$reason Para reiniciar a leitura, use read_file com $example. " +
            "Para continuar, use apenas start_line/end_line ou apenas start_char, conforme o retorno.", stepTitle = "Argumentos inválidos")
    }
    val hasLines = supplied("start_line") != null || supplied("end_line") != null
    if (supplied("start_char") != null) {
        val start = integer("start_char")
        if (start == null || start < 0 || (hasLines && start != 0))
            return invalid("Use start_char >= 0 sem start_line/end_line.")
        // Some callers supply zero as padding next to an explicit line range.
        // Standalone zero is still the first valid character offset.
        if (!hasLines) return readAgentCharWindow(file, start)
    }
    val startLine = integer("start_line") ?: 1
    if (startLine < 1 || (supplied("start_line") != null && integer("start_line") == null))
        return invalid("start_line deve ser um inteiro >= 1.")
    val defaultEnd = (startLine.toLong() + 249).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    val endLine = integer("end_line") ?: defaultEnd
    if (endLine < startLine || (supplied("end_line") != null && integer("end_line") == null))
        return invalid("end_line deve ser um inteiro >= start_line.")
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
            if (page.longLine || (page.lastFullLine < page.totalLines && startLine <= page.totalLines)) {
                val next = buildJsonObject {
                    put("path", file.absolutePath)
                    if (page.longLine) put("start_char", requireNotNull(read.longLineOffset))
                    else {
                        val nextLine = page.lastFullLine + 1
                        put("start_line", nextLine)
                        if (nextLine <= endLine && supplied("end_line") != null) put("end_line", endLine)
                    }
                }
                appendLine("[Próxima chamada read_file: $next]")
            }
        }
        ToolExecutionResult(true, out, stepTitle = "Arquivo lido", stepDetail = file.name)
    }.getOrElse { ToolExecutionResult(false, it.message ?: "Falha ao ler arquivo.", stepTitle = "Falha ao ler arquivo") }
}
