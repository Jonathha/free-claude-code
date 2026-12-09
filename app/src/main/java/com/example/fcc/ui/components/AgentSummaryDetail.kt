package com.example.fcc.ui.components

import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun AgentSummaryDetail(
    step: AgentStepRecord,
    loadingHeight: Dp,
    bottomObscured: Dp = 0.dp,
    onScrollabilityChanged: (Boolean) -> Unit,
) {
    val listState = rememberLazyListState()
    var showRaw by rememberSaveable(step.id) { mutableStateOf(false) }
    val reportScrollability by rememberUpdatedState(onScrollabilityChanged)
    LaunchedEffect(listState) {
        snapshotFlow {
            listState.layoutInfo.totalItemsCount > 0 && (listState.canScrollForward || listState.canScrollBackward)
        }.collect { reportScrollability(it) }
    }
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
            val rawSection = web?.let {
                SummaryDetailSection("Conteúdo retornado", result, summaryDetailTextChunks(result))
            }
            SummaryDetailPresentation(diff, web, sections, rawSection)
        }
    }
    Box(Modifier.fillMaxWidth().animateContentSize(animationSpec = tween(180))) {
        val content = prepared
        if (content == null) {
            Box(
                Modifier.fillMaxWidth().height(loadingHeight.coerceAtLeast(56.dp)).padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) { Text("Carregando atividade…") }
            return@Box
        }
        val (diff, web, sections, rawSection) = content
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = bottomObscured),
        ) {
            if (diff != null) {
                item { AgentDiffHeader(diff) }
                items(diff.lines) { line ->
                    Column {
                        AgentDiffRow(line)
                        if (line.text.length > AGENT_DIFF_LINE_PREVIEW_LIMIT) {
                            TextButton(onClick = { copyFullText(line.text) }) { Text("Copiar linha completa") }
                        }
                    }
                }
                if (diff.truncated || diff.note.isNotBlank()) item {
                    AgentDetailText("Detalhes", diff.note.ifBlank { "Visualização parcial das diferenças." })
                }
            } else if (web != null) {
                item { AgentWebActivityContent(web, showRaw) { showRaw = !showRaw } }
                if (showRaw && rawSection != null) detailSection(rawSection, ::copyFullText)
            } else {
                sections.forEach { detailSection(it, ::copyFullText) }
            }
            item { Spacer(Modifier.height(14.dp)) }
        }
    }
}

private fun LazyListScope.detailSection(section: SummaryDetailSection, copy: (String) -> Unit) {
    val (label, body, chunks) = section
    if (chunks.size > 1) item {
        TextButton(onClick = { copy(body) }) { Text("Copiar tudo: $label") }
    }
    items(chunks.size) { index ->
        AgentDetailText(if (index == 0) label else "", chunks[index])
    }
}

private data class SummaryDetailPresentation(
    val diff: AgentFileDiff?,
    val web: AgentWebActivity?,
    val sections: List<SummaryDetailSection>,
    val rawSection: SummaryDetailSection?,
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
