package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import java.io.File

internal fun LocalToolExecutor.executeSearchFiles(args: JsonObject): ToolExecutionResult {
        val query = args["query"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
        if (query.isEmpty()) {
            return ToolExecutionResult(false, "Erro de validação: argumento 'query' é obrigatório.", stepTitle = "Busca inválida")
        }
        val root = resolveReadablePath(args["path"]?.jsonPrimitiveOrNull()?.contentOrNull)
            ?: return ToolExecutionResult(false, "Diretório de busca inválido ou restrito.", stepTitle = "Diretório inválido")
        if (!root.exists() || !root.isDirectory) {
            return ToolExecutionResult(false, "Diretório de busca inválido: ${root.absolutePath}", stepTitle = "Diretório inválido")
        }
        val matches = mutableListOf<String>()
        var filesVisited = 0

        fun visit(dir: File) {
            if (matches.size >= 80 || filesVisited >= 400) return
            val children = dir.listFiles().orEmpty()
            for (child in children) {
                if (matches.size >= 80 || filesVisited >= 400) return
                if (terminalBridge.isSensitivePath(child) || !terminalBridge.allowsWorkspacePath(child)) continue
                if (child.isDirectory) {
                    visit(child)
                } else {
                    filesVisited++
                    if (child.name.contains(query, ignoreCase = true)) {
                        matches += "[arquivo] ${child.absolutePath}"
                    }
                    if (child.length() <= 128 * 1024) {
                        runCatching {
                            child.bufferedReader(Charsets.UTF_8).useLines { seq ->
                                seq.forEachIndexed { idx, line ->
                                    if (matches.size < 80 && line.contains(query, ignoreCase = true)) {
                                        matches += "${child.absolutePath}:${idx + 1}: ${line.trim().take(120)}"
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        visit(root)

        val out = if (matches.isEmpty()) {
            "Nenhuma ocorrência encontrada para '$query' em ${root.absolutePath}."
        } else {
            matches.joinToString("\n")
        }
        return ToolExecutionResult(
            ok = true,
            output = out,
            stepTitle = "Busca concluída",
            stepDetail = "${matches.size} resultado(s) para '$query'",
        )
    }
