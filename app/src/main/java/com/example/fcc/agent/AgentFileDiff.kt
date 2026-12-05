package com.example.fcc.agent

import kotlinx.serialization.Serializable

@Serializable
enum class AgentDiffKind { CONTEXT, ADD, REMOVE, GAP }

@Serializable
data class AgentDiffLine(
    val kind: AgentDiffKind,
    val oldLine: Int? = null,
    val newLine: Int? = null,
    val text: String = "",
)

@Serializable
data class AgentFileDiff(
    val path: String,
    val added: Int,
    val removed: Int,
    val lines: List<AgentDiffLine>,
    val truncated: Boolean = false,
    val note: String = "",
) {
    internal fun preview() = copy(lines = lines.take(6), truncated = truncated || lines.size > 6)
    internal fun redact(redact: (String) -> String) =
        copy(path = redact(path), lines = lines.map { it.copy(text = redact(it.text)) })
}
