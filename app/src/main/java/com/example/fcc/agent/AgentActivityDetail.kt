package com.example.fcc.agent

import kotlinx.serialization.Serializable

@Serializable
data class AgentActivityDetail(
    val stepId: String,
    val toolUseId: String,
    val toolName: String,
    val title: String,
    val request: String,
    val result: String = "",
    val status: AgentStepStatus = AgentStepStatus.RUNNING,
    val diff: AgentFileDiff? = null,
    val timestampMs: Long = System.currentTimeMillis(),
    val protocolResult: String? = null,
)
