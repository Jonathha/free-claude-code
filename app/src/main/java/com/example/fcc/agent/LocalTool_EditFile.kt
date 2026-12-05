package com.example.fcc.agent

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

internal fun LocalToolExecutor.executeEditFile(args: JsonObject): ToolExecutionResult {
    fun string(key: String) = (args[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
    val path = string("path").orEmpty()
    val old = string("old_string")
    val replacement = string("new_string")
    val all = (args["replace_all"] as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull
    if (path.isBlank() || old.isNullOrEmpty() || replacement == null || ("replace_all" in args && all == null)) {
        return ToolExecutionResult(false, "Informe path, old_string não vazio e new_string.", stepTitle = "Argumentos inválidos")
    }
    val target = resolveWritableWorkspacePath(path)
        ?: return ToolExecutionResult(false, "Caminho de escrita inválido: $path", stepTitle = "Caminho inválido")
    return runCatching {
        synchronized(fileReadVersions) {
            require(target.isFile && target.length() <= 512 * 1024) { "Arquivo inexistente ou muito grande." }
            val before = target.readBytes()
            fileReadVersions.requireCurrent(target, before)
            val beforeText = decodeEditableText(before)
            val afterText = exactEditWithLineEndings(beforeText, old, replacement, all == true)
            val after = afterText.toByteArray(Charsets.UTF_8)
            val diff = buildFileDiff(target.absolutePath, beforeText, afterText)
            if (!before.contentEquals(after)) replaceWorkspaceBytes(target, after, before)
            fileReadVersions.record(target, after, false)
            val detail = if (before.contentEquals(after)) "Nenhuma alteração necessária." else "Trecho substituído com sucesso."
            ToolExecutionResult(true, "${target.absolutePath}: $detail\nTrecho anterior:\n$old\nNovo trecho:\n$replacement",
                stepTitle = "Arquivo editado", stepDetail = target.name, fileDiff = diff)
        }
    }.getOrElse { ToolExecutionResult(false, it.message ?: "Falha na edição.", stepTitle = "Erro ao editar arquivo", stepDetail = target.name) }
}
