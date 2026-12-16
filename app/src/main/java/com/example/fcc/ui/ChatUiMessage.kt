package com.example.fcc.ui

import androidx.compose.runtime.Immutable
import com.example.fcc.agent.AgentPhase
import com.example.fcc.agent.AgentStepRecord
import com.example.fcc.agent.PreviewArtifactRecord
import com.example.fcc.agent.ResearchCitation
import com.example.fcc.agent.ResearchSource
import java.util.UUID

@Immutable
data class ChatUiMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String,
    val text: String,
    val thinking: String = "",
    val modelLabel: String = "",
    val imagePath: String? = null,
    val imageMimeType: String? = null,
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
    val agentSteps: List<AgentStepRecord> = emptyList(),
    val previewArtifacts: List<PreviewArtifactRecord> = emptyList(),
    val activePhase: AgentPhase = AgentPhase.IDLE,
    val activePhaseLabel: String = "",
    val editScope: String? = null,
    val streamErrorDetail: String? = null,
    val researchSources: List<ResearchSource> = emptyList(),
    val researchCitations: List<ResearchCitation> = emptyList(),
)

data class ChatConversationSummary(
    val id: String,
    val title: String,
    val updatedAtMs: Long,
    val messageCount: Int,
    val isPinned: Boolean = false,
)
