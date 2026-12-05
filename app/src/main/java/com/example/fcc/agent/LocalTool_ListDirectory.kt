package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.contentOrNull
import java.io.File

internal fun LocalToolExecutor.executeListDirectory(args: JsonObject): ToolExecutionResult {
        val rawPath = args["path"]?.jsonPrimitiveOrNull()?.contentOrNull
        val depth = (args["max_depth"]?.jsonPrimitiveOrNull()?.intOrNull ?: 1).coerceIn(1, 3)
        val dir = resolveReadablePath(rawPath)
        if (dir == null || !dir.exists() || !dir.isDirectory) {
            return ToolExecutionResult(
                ok = false,
                output = "Diretório não encontrado ou inacessível: ${rawPath ?: terminalBridge.currentWorkingDirectory()}",
                stepTitle = "Falha ao listar diretório",
            )
        }
        val lines = mutableListOf<String>()
        fun walk(current: File, currentDepth: Int, prefix: String) {
            if (lines.size >= 250) return
            val children = current.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() })).orEmpty()
            for (child in children) {
                if (terminalBridge.isSensitivePath(child) || !terminalBridge.allowsWorkspacePath(child)) continue
                if (lines.size >= 250) {
                    lines += "... [listagem truncada em 250 itens]"
                    return
                }
                if (child.isDirectory) {
                    lines += "$prefix${child.name}/"
                    if (currentDepth < depth) {
                        walk(child, currentDepth + 1, "$prefix  ")
                    }
                } else {
                    lines += "$prefix${child.name} (${child.length()} B)"
                }
            }
        }
        walk(dir, 1, "")
        val out = buildString {
            appendLine("Diretório: ${dir.absolutePath}")
            if (lines.isEmpty()) append("(vazio)")
            else lines.forEach { appendLine(it) }
        }.trimEnd()
        return ToolExecutionResult(
            ok = true,
            output = out,
            stepTitle = "Diretório listado",
            stepDetail = "${lines.size} item(ns) em ${dir.name}",
        )
    }
