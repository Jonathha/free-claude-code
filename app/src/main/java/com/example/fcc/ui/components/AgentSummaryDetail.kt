package com.example.fcc.ui.components

import android.widget.Toast

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun AgentSummaryDetail(step: AgentStepRecord) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    fun copyFullText(text: String) {
        if (text.length <= 250_000 && runCatching { clipboard.setText(AnnotatedString(text)) }.isSuccess) return
        Toast.makeText(context, "O conteúdo é grande demais para copiar de uma vez.", Toast.LENGTH_SHORT).show()
    }
    val prepared by produceState<SummaryDetailPresentation?>(null, step) {
        val activity = withContext(Dispatchers.IO) {
            val file = File(step.activityPath)
            if (step.activityPath.isNotBlank() && isWithinWorkspace(File(context.filesDir, "agent_workspaces"), file))
                readAgentActivity(file) else null
        }
        value = withContext(Dispatchers.Default) {
            val request = activity?.request ?: step.requestDetail
            val result = activity?.result ?: step.resultDetail
            val diff = activity?.diff ?: step.diffPreview
            val web = if (diff == null) agentWebActivity(step, request, result) else null
            val sections = if (diff == null && web == null) activitySections(step, request, result).map { (label, body) ->
                SummaryDetailSection(label, body, summaryDetailTextChunks(body))
            } else emptyList()
            SummaryDetailPresentation(diff, web, sections, result)
        }
    }
    val (diff, web, sections, result) = prepared ?: return
    LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (diff != null) {
            item { AgentDiffHeader(diff) }
            items(diff.lines) { line ->
                Column {
                    AgentDiffRow(line)
                    if (line.text.length > AGENT_DIFF_LINE_PREVIEW_LIMIT) {
                        TextButton(onClick = { copyFullText(line.text) }) {
                            Text("Copiar linha completa")
                        }
                    }
                }
            }
            if (diff.truncated || diff.note.isNotBlank()) item {
                AgentDetailText("Detalhes", diff.note.ifBlank { "Visualização parcial das diferenças." })
            }
        } else if (web != null) {
            item { AgentWebActivityContent(web, result) }
        } else {
            sections.forEach { (label, body, chunks) ->
                if (chunks.size > 1) item {
                    TextButton(onClick = { copyFullText(body) }) { Text("Copiar tudo: $label") }
                }
                items(chunks.size) { index ->
                    AgentDetailText(if (index == 0) label else "", chunks[index])
                }
            }
        }
        item { Spacer(Modifier.height(14.dp)) }
    }
}

private data class SummaryDetailPresentation(
    val diff: AgentFileDiff?,
    val web: AgentWebActivity?,
    val sections: List<SummaryDetailSection>,
    val result: String,
)

private data class SummaryDetailSection(val label: String, val body: String, val chunks: List<String>)

internal fun summaryDetailTextChunks(body: String): List<String> {
    val chunkSize = 4_096
    if (body.length <= chunkSize) return listOf(body)
    return buildList {
        var start = 0
        while (start < body.length) {
            val limit = minOf(start + chunkSize, body.length)
            val lineBreak = if (limit < body.length) {
                (limit - 1 downTo start + chunkSize / 2).firstOrNull { body[it] == '\n' } ?: -1
            } else -1
            val end = when {
                lineBreak >= start + chunkSize / 2 -> lineBreak + 1
                limit < body.length && body[limit].isLowSurrogate() -> limit - 1
                else -> limit
            }
            add(body.substring(start, end))
            start = end
        }
    }
}
