package com.example.fcc.ui.components

import com.example.fcc.agent.*

internal fun agentActivityLabel(
    steps: List<AgentStepRecord>, activePhase: AgentPhase, activePhaseLabel: String, running: Boolean,
): String {
    if (running) return activePhaseLabel.ifBlank {
        steps.lastOrNull { it.status == AgentStepStatus.RUNNING }?.title
            ?: activePhase.defaultLabel.ifBlank { "Processando tarefa" }
    }
    if (steps.isEmpty()) return activePhaseLabel.ifBlank { "Tarefa local concluída" }
    val tools = steps.filterNot { isSummaryNote(it) }
    if (tools.isEmpty()) return if (steps.last().status == AgentStepStatus.ERROR) "Análise interrompida"
        else steps.lastOrNull { it.toolName == "progress_note" }?.title ?: "Análise concluída"
    fun countFiles(names: Set<String>) = tools.filter { it.toolName in names && it.status == AgentStepStatus.DONE }
        .map { it.filePath.ifBlank { it.detail.ifBlank { it.id } } }.distinct().size
    val edited = countFiles(setOf("edit_file", "write_file"))
    val read = countFiles(setOf("read_file"))
    val commands = tools.count { it.toolName == "run_terminal_command" || it.toolName == "git_clone" }
    val searches = tools.count { it.toolName == "search_files" || it.toolName == "web_search" }
    val others = tools.count { it.toolName !in setOf("edit_file", "write_file", "read_file", "run_terminal_command", "git_clone", "search_files", "web_search") ||
        (it.status != AgentStepStatus.DONE && it.toolName in setOf("edit_file", "write_file", "read_file")) }
    val parts = buildList {
        if (edited > 0) add(if (edited == 1) "Editou um arquivo" else "Editou $edited arquivos")
        if (read > 0) add(if (read == 1) "Leu um arquivo" else "Leu $read arquivos")
        if (commands > 0) add(if (commands == 1) "Executou um comando" else "Executou $commands comandos")
        if (searches > 0) add(if (searches == 1) "Fez uma busca" else "Fez $searches buscas")
        if (others > 0) add(if (others == 1) "Executou uma etapa" else "Executou $others etapas")
    }
    return parts.joinToString(", ") { it.replaceFirstChar { c -> c.lowercase() } }
        .replaceFirstChar { it.uppercase() }.ifBlank { tools.last().title }
}

internal fun isSummaryNote(step: AgentStepRecord): Boolean =
    step.iconKind == AgentStepIconKind.THINKING && (step.toolName.isBlank() || step.toolName == "progress_note")

internal fun activityTitle(step: AgentStepRecord): String {
    if (isSummaryNote(step)) return if (step.toolName == "progress_note") step.title else if (step.status == AgentStepStatus.RUNNING) "Analisando" else if (step.status == AgentStepStatus.ERROR) "Análise interrompida" else "Análise concluída"
    if (step.status != AgentStepStatus.DONE || step.filePath.isBlank()) return step.title
    val name = java.io.File(step.filePath).name
    return when (step.toolName) {
        "read_file" -> "$name lido"
        "edit_file", "write_file" -> "$name editado"
        else -> step.title
    }
}
