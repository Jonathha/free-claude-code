package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import java.io.File

internal fun LocalToolExecutor.executeSearchFiles(args: JsonObject): ToolExecutionResult {
        val query = args["query"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
        if (query.isEmpty()) {
            return ToolExecutionResult(false, "Erro de validação: argumento 'query' é obrigatório.", stepTitle = "Busca inválida")
        }
        val regex = args["regex"]?.jsonPrimitiveOrNull()?.booleanOrNull ?: false
        val glob = args["glob"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty().ifBlank { "*" }
        val context = (args["context_lines"]?.jsonPrimitiveOrNull()?.intOrNull ?: 0).coerceIn(0, 3)
        if (query.length > 512 || glob.length > 256) return ToolExecutionResult(false, "Busca excede o limite de expressão.", stepTitle = "Busca inválida")
        val matcher = runCatching { SearchQuery(query, regex) }.getOrElse {
            return ToolExecutionResult(false, "Expressão regular inválida.", stepTitle = "Busca inválida")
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
        val deadline = System.nanoTime() + 5_000_000_000L
        fun expired() = System.nanoTime() >= deadline
        fun matchesQuery(value: String) = try { matcher.matches(value) } catch (_: SearchBudgetExceeded) { incomplete = true; false } catch (_: StackOverflowError) { incomplete = true; false }

        fun visit(dir: File, depth: Int) {
            if (matches.size >= 80 || filesVisited >= 400 || visitedDirs.size >= 1000 || depth > 64 || expired()) {
                incomplete = true; return
            }
            val canonical = runCatching { dir.canonicalPath }.getOrNull() ?: run { incomplete = true; return }
            if (!visitedDirs.add(canonical)) return
            val children = dir.listFiles() ?: run { incomplete = true; return }
            for (child in children) {
                if (matches.size >= 80 || filesVisited >= 400 || expired()) { incomplete = true; return }
                if (terminalBridge.isSensitivePath(child) || !terminalBridge.allowsWorkspacePath(child)) continue
                if (child.isDirectory) {
                    visit(child, depth + 1)
                } else {
                    filesVisited++
                    if (!matchesFilenameGlob(child.name, glob)) continue
                    if (matchesQuery(child.name)) {
                        matches += "[arquivo] ${child.absolutePath}"
                    }
                    if (child.isFile && child.length() <= 128 * 1024) {
                        runCatching {
                            child.bufferedReader(Charsets.UTF_8).useLines { seq ->
                                val lines = seq.take(20_001).toList()
                                if (lines.size > 20_000) incomplete = true
                                for (idx in 0 until minOf(lines.size, 20_000)) {
                                    if (matches.size >= 80 || expired()) { incomplete = true; break }
                                    if (!matchesQuery(lines[idx])) continue
                                    val excerpt = (maxOf(0, idx - context)..minOf(lines.lastIndex, idx + context))
                                        .joinToString("\n") { i -> "${child.absolutePath}:${i + 1}: ${lines[i].trim().take(120)}" }
                                    matches += excerpt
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
            output = if (incomplete || matches.size >= 80) "$out\n[Busca parcial: limites de tempo, expressão, arquivos, diretórios, tamanho ou leitura atingidos.]" else out,
            stepTitle = "Busca concluída",
            stepDetail = "${matches.size} resultado(s) para '$query'",
        )
    }
