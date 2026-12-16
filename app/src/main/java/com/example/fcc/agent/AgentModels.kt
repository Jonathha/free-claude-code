package com.example.fcc.agent

import kotlinx.serialization.Serializable
import java.util.UUID

enum class AgentPhase(val defaultLabel: String) {
    IDLE(""),
    RECEIVING_REQUEST("Recebendo solicitação"),
    ANALYZING_TASK("Analisando solicitação"),
    PLANNING_STEP("Planejando etapa"),
    EXECUTING_TOOLS("Executando ferramenta local"),
    ANALYZING_RESULTS("Analisando resultado"),
    CONTINUING_TASK("Continuando tarefa"),
    STREAMING_FINAL("Finalizando resposta"),
    COMPLETED("Concluído"),
    FAILED("Falha na execução"),
    CANCELLED("Execução interrompida"),
}

@Serializable
enum class AgentStepStatus {
    RUNNING,
    DONE,
    ERROR,
}

@Serializable
enum class AgentStepIconKind {
    THINKING,
    TERMINAL,
    FILE,
    SEARCH,
    DEVICE,
    PREVIEW,
    SHIELD,
}

@Serializable
data class AgentStepRecord(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val detail: String = "",
    val toolName: String = "",
    val status: AgentStepStatus = AgentStepStatus.RUNNING,
    val iconKind: AgentStepIconKind = AgentStepIconKind.THINKING,
    val timestampMs: Long = System.currentTimeMillis(),
    /** Posição (em caracteres) do texto da resposta no momento em que este passo começou; define onde ele aparece entre os trechos de texto. */
    val textOffset: Int = 0,
    val requestDetail: String = "",
    val resultDetail: String = "",
    val filePath: String = "",
    val activityPath: String = "",
    val diffPreview: AgentFileDiff? = null,
)

@Serializable
data class PreviewArtifactRecord(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val filePath: String,
    val htmlContent: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
)

data class AgentCapabilitiesSnapshot(
    val workspacePath: String,
    val filesDirPath: String,
    val currentWorkingDir: String,
    val shizukuStatusLabel: String,
    val shizukuReady: Boolean,
    val shizukuUid: Int?,
    val availableBinaries: List<String>,
    val deviceModel: String,
    val androidSdkInt: Int,
    val supportedAbis: List<String>,
    val freeSpaceMb: Long,
    val proxyRunning: Boolean,
    val proxyPort: Int,
    val activeModelRef: String,
    val conversationScope: String? = null,
)

data class ToolExecutionResult(
    val ok: Boolean,
    val output: String,
    val isError: Boolean = !ok,
    val stepTitle: String,
    val stepDetail: String = "",
    val previewArtifact: PreviewArtifactRecord? = null,
    val fileDiff: AgentFileDiff? = null,
)
