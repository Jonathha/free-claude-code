package com.example.fcc.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.example.fcc.agent.AgentPhase
import com.example.fcc.agent.AgentStepRecord

@Composable
internal fun rememberAgentActivityLabel(
    steps: List<AgentStepRecord>, activePhase: AgentPhase, activePhaseLabel: String, running: Boolean,
): String = remember(steps, activePhase, activePhaseLabel, running) {
    agentActivityLabel(steps, activePhase, activePhaseLabel, running)
}
