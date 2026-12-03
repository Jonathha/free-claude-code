package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.contentOrNull
import java.io.File

internal fun LocalToolExecutor.executeReadFile(args: JsonObject): ToolExecutionResult {
        val rawPath = args["path"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
        if (rawPath.isEmpty()) {
            return ToolExecutionResult(false, "Erro de validação: argumento 'path' é obrigatório.", stepTitle = "Caminho ausente")
        }
        val file = resolveReadablePath(rawPath)
        if (file == null || !file.exists() || !file.isFile) {
            return ToolExecutionResult(false, "Arquivo não encontrado ou restrito: $rawPath", stepTitle = "Arquivo não encontrado")
        }
        if (file.length() > 512 * 1024) {
            return ToolExecutionResult(
                ok = false,
                output = "Arquivo muito grande (${file.length()} bytes). Use comandos com head/tail/grep para ler trechos específicos.",
                stepTitle = "Arquivo muito grande",
            )
        }
        val startLine = (args["start_line"]?.jsonPrimitiveOrNull()?.intOrNull ?: 1).coerceAtLeast(1)
        val endLine = (args["end_line"]?.jsonPrimitiveOrNull()?.intOrNull ?: (startLine + 249)).coerceAtLeast(startLine)

        val allLines = file.readLines(Charsets.UTF_8)
        val fromIdx = (startLine - 1).coerceAtMost(allLines.size)
        val toIdx = endLine.coerceAtMost(allLines.size)
        val slice = allLines.subList(fromIdx, toIdx)
        val formatted = buildString {
            appendLine("Arquivo: ${file.absolutePath} (linhas ${if (slice.isEmpty()) 0 else startLine}..${fromIdx + slice.size} de ${allLines.size})")
            slice.forEachIndexed { idx, line ->
                appendLine("${startLine + idx}: $line")
            }
        }.trimEnd().take(16_000)

        return ToolExecutionResult(
            ok = true,
            output = formatted,
            stepTitle = "Arquivo lido",
            stepDetail = file.name,
        )
    }
