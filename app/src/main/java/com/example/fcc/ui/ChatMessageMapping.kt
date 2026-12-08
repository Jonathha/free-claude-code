package com.example.fcc.ui

import com.example.fcc.agent.AgentPhase
import com.example.fcc.config.ChatMessageRecord

internal fun ChatUiMessage.toRecord(): ChatMessageRecord = ChatMessageRecord(
    id = id,
    role = role,
    text = text,
    thinking = thinking,
    modelLabel = modelLabel,
    imagePath = imagePath,
    imageMimeType = imageMimeType,
    isStreaming = false,
    isError = isError,
    agentSteps = agentSteps,
    previewArtifacts = previewArtifacts,
    editScope = editScope,
    streamErrorDetail = streamErrorDetail,
    researchSources = researchSources,
    researchCitations = researchCitations,
)

internal fun ChatMessageRecord.toUi(): ChatUiMessage = ChatUiMessage(
    id = id,
    role = role,
    text = text,
    thinking = thinking,
    modelLabel = modelLabel,
    imagePath = imagePath,
    imageMimeType = imageMimeType,
    isStreaming = false,
    isError = isError,
    agentSteps = agentSteps,
    previewArtifacts = previewArtifacts,
    editScope = editScope,
    streamErrorDetail = streamErrorDetail,
    researchSources = researchSources,
    researchCitations = researchCitations,
    activePhase = when {
        isError -> AgentPhase.FAILED
        agentSteps.isNotEmpty() || previewArtifacts.isNotEmpty() -> AgentPhase.COMPLETED
        else -> AgentPhase.IDLE
    },
)
