package com.example.fcc.agent

import kotlinx.serialization.json.*
import java.io.File

internal fun LocalToolExecutor.executeRecallExecution(args: JsonObject): ToolExecutionResult = runCatching {
    val internal = terminalBridge.agentInternalDir ?: error("Registro disponível apenas por conversa.")
    val root = File(internal, "activities").canonicalFile
    fun field(key: String) = (args[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
    val anchor = field("anchor")
    val step = field("step_id")
    val tool = field("tool")
    val idPattern = Regex("[A-Za-z0-9_-]{1,128}")
    require(anchor.isEmpty() || anchor.matches(idPattern)) { "Âncora inválida." }
    require(step.isEmpty() || (step.matches(idPattern) && anchor.isNotEmpty())) { "Informe anchor e step_id válidos." }
    val dirs = if (anchor.isNotEmpty()) listOf(File(root, anchor))
        else root.listFiles().orEmpty().filter { it.isDirectory }.sortedByDescending { it.lastModified() }.take(40)
    val items = dirs.flatMap { dir ->
        if (!isWithinWorkspace(root, dir)) emptyList()
        else if (step.isNotEmpty()) listOf(File(dir, "$step.json"))
        else dir.listFiles().orEmpty().filter { it.name.endsWith(".json") }.sortedByDescending { it.lastModified() }.take(40)
    }.filter { it.isFile && isWithinWorkspace(root, it) }.sortedByDescending { it.lastModified() }
        .take(200).asSequence().mapNotNull { file -> readAgentActivity(file)?.let { file.parentFile?.name.orEmpty() to it } }
        .filter { (_, detail) -> tool.isEmpty() || detail.toolName == tool }.take(if (step.isNotEmpty()) 1 else 20).toList()
    val result = items.map { (anchorId, detail) -> buildJsonObject {
        put("anchor", anchorId); put("step_id", detail.stepId); put("tool", detail.toolName)
        put("status", detail.status.name); put("title", detail.title)
        put("request", detail.request.take(if (step.isEmpty()) 500 else 8_000))
        put("result", detail.result.take(if (step.isEmpty()) 700 else 16_000))
    } }
    ToolExecutionResult(true, JsonArray(result).toString(), stepTitle = "Registro consultado",
        stepDetail = "${result.size} etapa(s)")
}.getOrElse { ToolExecutionResult(false, it.message ?: "Falha no registro.", stepTitle = "Erro de recuperação") }
