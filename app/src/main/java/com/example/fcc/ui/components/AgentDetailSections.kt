package com.example.fcc.ui.components

import com.example.fcc.agent.AgentStepRecord
import com.example.fcc.agent.AgentStepStatus
import kotlinx.serialization.json.*

internal fun activitySections(step: AgentStepRecord, request: String, result: String): List<Pair<String, String>> = buildList {
    fun objectOrNull(raw: String) = runCatching { Json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
    fun field(obj: JsonObject?, name: String) = (obj?.get(name) as? JsonPrimitive)?.contentOrNull.orEmpty()
    val req = objectOrNull(request)
    val res = objectOrNull(result)
    val command = if (step.toolName == "run_terminal_command") field(req, "command") else ""
    if (request.isNotBlank()) add("Solicitação" to command.ifBlank { request })
    val desc = field(req, "description")
    if (desc.isNotBlank()) add("Descrição" to desc)
    if (step.toolName == "run_terminal_command" && res != null && "exit_code" in res) {
        val stdout = field(res, "stdout")
        val stderr = field(res, "stderr")
        val body = buildString {
            appendLine("Exit code ${field(res, "exit_code")}")
            if (stdout.isNotBlank()) appendLine(stdout)
            if (stderr.isNotBlank()) appendLine(stderr)
        }.trimEnd()
        add((if (step.status == AgentStepStatus.ERROR) "Erro" else "Resposta") to body)
        val cwd = field(res, "cwd")
        if (cwd.isNotBlank()) add("Diretório" to cwd)
    } else if (result.isNotBlank()) add((if (step.status == AgentStepStatus.ERROR) "Erro" else "Resposta") to result)
    if (isEmpty()) add("Detalhes" to step.detail.ifBlank {
        if (step.status == AgentStepStatus.RUNNING) "Em execução" else "Detalhes não disponíveis."
    })
}
