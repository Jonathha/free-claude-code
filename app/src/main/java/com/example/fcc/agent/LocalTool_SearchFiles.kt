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
        val visitedDirs = mutableSetOf<String>()
        var incomplete = false

        fun visit(dir: File, depth: Int) {
            if (matches.size >= 80 || filesVisited >= 400 || visitedDirs.size >= 1000 || depth > 64) {
                incomplete = true; return
            }
            val canonical = runCatching { dir.canonicalPath }.getOrNull() ?: run { incomplete = true; return }
            if (!visitedDirs.add(canonical)) return
            val children = dir.listFiles() ?: run { incomplete = true; return }
            for (child in children) {
                if (matches.size >= 80 || filesVisited >= 400) { incomplete = true; return }
                if (terminalBridge.isSensitivePath(child) || !terminalBridge.allowsWorkspacePath(child)) continue
                if (child.isDirectory) {
                    visit(child, depth + 1)
                } else {
                    filesVisited++
                    if (child.name.contains(query, ignoreCase = true)) {
                        matches += "[arquivo] ${child.absolutePath}"
                    }
                    if (child.isFile && child.length() <= 128 * 1024) {
                        runCatching {
                            child.bufferedReader(Charsets.UTF_8).useLines { seq ->
                                seq.forEachIndexed { idx, line ->
                                    if (matches.size < 80 && line.contains(query, ignoreCase = true)) {
                                        matches += "${child.absolutePath}:${idx + 1}: ${line.trim().take(120)}"
                                    }
                                }
                            }
                        }.onFailure { incomplete = true }
                    } else {
                        incomplete = true
                    }
                }
            }
        }
        visit(root, 0)

        val out = if (matches.isEmpty()) {
            "Nenhuma ocorrência encontrada para '$query' em ${root.absolutePath}."
        } else {
            matches.joinToString("\n")
        }
        return ToolExecutionResult(
            ok = true,
            output = if (incomplete || matches.size >= 80) "$out\n[Busca parcial: limites de arquivos, diretórios, tamanho ou leitura atingidos.]" else out,
            stepTitle = "Busca concluída",
            stepDetail = "${matches.size} resultado(s) para '$query'",
        )
    }
