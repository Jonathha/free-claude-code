package com.example.fcc.agent

import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun LocalToolExecutor.readAgentCharWindow(file: File, requestedStart: Int): ToolExecutionResult = runCatching {
    val bytes = file.inputStream().use { input ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            require(output.size() + count <= MAX_EDITABLE_FILE_BYTES) { "Leitura por caracteres limitada a arquivos editáveis de até 2 MB." }
            output.write(buffer, 0, count)
        }
        output.toByteArray()
    }
    val text = decodeEditableText(bytes)
    require(requestedStart <= text.length) { "start_char fora do arquivo (total: ${text.length})." }
    val start = if (requestedStart > 0 && text.getOrNull(requestedStart)?.isLowSurrogate() == true &&
        text[requestedStart - 1].isHighSurrogate()) requestedStart - 1 else requestedStart
    var end = minOf(text.length, start + 12_000)
    if (end < text.length && text[end].isLowSurrogate() && text[end - 1].isHighSurrogate()) end--
    fileReadVersions.recordCharRead(file, bytes, start, end, text.length)
    val result = buildString {
        appendLine("Arquivo: ${file.absolutePath} (caracteres UTF-16 [$start, $end), total ${text.length})")
        appendLine("Trecho exato:")
        append(text.substring(start, end))
        append("\n[Fim do trecho")
        if (end < text.length) append("; next_start_char=$end")
        append("]")
        if (end < text.length) {
            val next = buildJsonObject { put("path", file.absolutePath); put("start_char", end) }
            append("\n[Próxima chamada read_file: $next]")
        }
    }
    ToolExecutionResult(true, result, stepTitle = "Arquivo lido", stepDetail = file.name)
}.getOrElse { ToolExecutionResult(false, it.message ?: "Falha ao ler trecho.", stepTitle = "Falha ao ler arquivo") }
