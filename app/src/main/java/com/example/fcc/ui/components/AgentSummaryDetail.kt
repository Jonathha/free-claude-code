package com.example.fcc.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.fcc.agent.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun AgentSummaryDetail(step: AgentStepRecord) {
    val context = LocalContext.current
    val activity by produceState<AgentActivityDetail?>(null, step.activityPath, step.status) {
        value = withContext(Dispatchers.IO) {
            val file = File(step.activityPath)
            if (step.activityPath.isNotBlank() && isWithinWorkspace(File(context.filesDir, "agent_workspaces"), file))
                readAgentActivity(file) else null
        }
    }
    val request = activity?.request ?: step.requestDetail
    val result = activity?.result ?: step.resultDetail
    val diff = activity?.diff ?: step.diffPreview
    val sections = remember(request, result, step.status, step.detail, step.toolName, step.title) {
        activitySections(step, request, result)
    }
    val web = remember(step, request, result) { agentWebActivity(step, request, result) }
    LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (diff != null) {
            item { AgentDiffHeader(diff) }
            items(diff.lines) { AgentDiffRow(it) }
            if (diff.truncated || diff.note.isNotBlank()) item {
                AgentDetailText("Detalhes", diff.note.ifBlank { "Visualização parcial das diferenças." })
            }
        } else if (web != null) {
            item { AgentWebActivityContent(web, result) }
        } else {
            items(sections) { (label, body) -> AgentDetailText(label, body) }
        }
        item { Spacer(Modifier.height(14.dp)) }
    }
}
