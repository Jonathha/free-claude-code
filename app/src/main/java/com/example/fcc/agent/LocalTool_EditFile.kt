package com.example.fcc.agent

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

internal fun LocalToolExecutor.executeEditFile(args: JsonObject): ToolExecutionResult {
    fun string(key: String) = (args[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
    val path = string("path").orEmpty()
    val old = string("old_string")
    val replacement = string("new_string")
    val replaceAll = args["replace_all"]?.takeUnless { it == JsonNull }
    val all = (replaceAll as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull
    if (replaceAll != null && all == null)
        return ToolExecutionResult(false, "replace_all deve ser true, false ou omitido.", stepTitle = "Argumentos inválidos")
    if (path.isBlank() || old.isNullOrEmpty() || replacement == null) {
        return ToolExecutionResult(false, "Informe path, old_string não vazio e new_string.", stepTitle = "Argumentos inválidos")
    }
    val target = resolveWritableWorkspacePath(path)
        ?: return ToolExecutionResult(false, "Caminho de escrita inválido: $path", stepTitle = "Caminho inválido")
    return runCatching {
        synchronized(fileReadVersions) {
            require(target.isFile && target.length() <= MAX_EDITABLE_FILE_BYTES) { "Arquivo inexistente ou muito grande." }
            val before = target.readBytes()
            val readRanges = fileReadVersions.readRangesForEdit(target, before)
            val readOffsets = fileReadVersions.readOffsetsForEdit(target, before)
            val beforeText = decodeEditableText(before)
            val afterText = exactEditWithLineEndings(beforeText, old, replacement, all == true, readRanges, readOffsets)
            val after = afterText.toByteArray(Charsets.UTF_8)
            require(after.size <= MAX_EDITABLE_FILE_BYTES) { "Resultado acima do limite de edição de 2 MB." }
            val diff = buildFileDiff(target.absolutePath, beforeText, afterText)
            if (!before.contentEquals(after)) replaceWorkspaceBytes(target, after, before)
            fileReadVersions.recordEdit(target, before, after)
            val detail = if (before.contentEquals(after)) "Nenhuma alteração necessária." else "Trecho substituído com sucesso."
            ToolExecutionResult(true, "${target.absolutePath}: $detail",
                stepTitle = "Arquivo editado", stepDetail = target.name, fileDiff = diff)
        }
    }.getOrElse { ToolExecutionResult(false, it.message ?: "Falha na edição.", stepTitle = "Erro ao editar arquivo", stepDetail = target.name) }
}
