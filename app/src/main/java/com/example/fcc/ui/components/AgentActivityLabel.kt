package com.example.fcc.ui.components

import com.example.fcc.agent.AgentPhase
import com.example.fcc.agent.AgentStepIconKind
import com.example.fcc.agent.AgentStepRecord
import com.example.fcc.agent.AgentStepStatus

internal fun agentActivityLabel(
    steps: List<AgentStepRecord>, activePhase: AgentPhase, activePhaseLabel: String, running: Boolean,
): String = if (running) {
    activePhaseLabel.ifBlank {
        steps.lastOrNull { it.status == AgentStepStatus.RUNNING }?.title
            ?: activePhase.defaultLabel.ifBlank { "Processando tarefa" }
    }
} else {
    when (steps.size) {
        0 -> activePhaseLabel.ifBlank { "Tarefa local concluída" }
        1 -> steps.first().title
        else -> if (steps.any { it.iconKind == AgentStepIconKind.PREVIEW }) {
            "Executou ${steps.size} etapas e gerou prévia"
        } else {
            "Executou ${steps.size} etapas locais"
        }
    }
}
