package com.example.fcc.agent

import com.example.fcc.model.FccConfig
import kotlinx.serialization.json.JsonPrimitive

internal const val AGENT_CUSTOMIZATION_HEADER = "## [PREFERÊNCIA DE RESPOSTA DO USUÁRIO]"
internal const val AGENT_INVESTIGATION_HEADER = "## [INVESTIGAÇÃO E USO DE FONTES]"

internal fun agentInstructionBlocks(
    config: FccConfig,
    hasInvestigationResult: Boolean,
    includeCustomization: Boolean = true,
): List<String> = buildList {
    if (includeCustomization) {
        val preference = config.agentCustomization.trim().take(FccConfig.AGENT_CUSTOMIZATION_MAX_CHARS)
        if (preference.isNotEmpty()) {
            add("$AGENT_CUSTOMIZATION_HEADER\nConsidere esta preferência quando compatível com o pedido atual, " +
                "as permissões e as regras do agente. Ela substitui apenas uma preferência anterior das configurações, sem formar uma nova tarefa. " +
                "Aplique a preferência sem citá-la na resposta. Valor (texto JSON): " +
                JsonPrimitive(preference))
        }
    }
    if (hasInvestigationResult) add(buildAgentResearchPrompt())
}

internal fun ParsedToolCall.producesInvestigationResult(succeeded: Boolean): Boolean {
    if (!succeeded || validationError != null) return false
    return when (name) {
        "web_search", "git_clone", "read_file", "search_files", "list_directory",
        "run_terminal_command", "run_subagent" -> true
        "fetch_url" -> when (val method = input["method"]) {
            null -> true
            is JsonPrimitive -> method.isString &&
                method.content.trim().uppercase() in setOf("GET", "HEAD")
            else -> false
        }
        else -> false
    }
}
