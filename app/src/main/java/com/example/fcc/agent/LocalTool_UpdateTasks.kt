package com.example.fcc.agent

import android.util.AtomicFile
import kotlinx.serialization.json.*
import java.io.File

internal fun LocalToolExecutor.executeUpdateTasks(args: JsonObject): ToolExecutionResult = runCatching {
    val dir = terminalBridge.agentInternalDir ?: error("Tarefas persistentes exigem uma conversa.")
    val file = AtomicFile(File(dir, "tasks.json"))
    val supplied = args["tasks"]
    val tasks = if (supplied == null) {
        if (!file.baseFile.exists()) JsonArray(emptyList())
        else Json.parseToJsonElement(file.readFully().toString(Charsets.UTF_8)).jsonArray
    } else {
        val next = validateAgentTasks(supplied as? JsonArray ?: error("tasks deve ser uma lista."))
        dir.mkdirs()
        val stream = file.startWrite()
        try {
            stream.write(next.toString().toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
        next
    }
    ToolExecutionResult(true, tasks.toString(), stepTitle = "Tarefas atualizadas",
        stepDetail = "${tasks.size} tarefa(s)")
}.getOrElse { ToolExecutionResult(false, it.message ?: "Falha nas tarefas.", stepTitle = "Erro de tarefas") }
