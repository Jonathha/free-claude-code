package com.example.fcc.ui.components

import android.annotation.SuppressLint
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.example.fcc.agent.PreviewArtifactRecord
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PreviewSheetDialog(
    artifact: PreviewArtifactRecord,
    onDismiss: () -> Unit,
    onActionMessage: (String) -> Unit = {},
) {
    val context = LocalContext.current
    var loadState by remember(artifact.id) { mutableStateOf(PreviewLoadState.INITIALIZING) }
    var errorDetail by remember(artifact.id) { mutableStateOf("") }
    var reloadNonce by remember(artifact.id) { mutableIntStateOf(0) }
    val source = Triple(artifact.filePath, artifact.htmlContent, reloadNonce)
    var resolved by remember(artifact.id) { mutableStateOf<ResolvedPreview?>(null) }
    LaunchedEffect(artifact.id, source) {
        loadState = PreviewLoadState.INITIALIZING
        val content = withContext(Dispatchers.IO) {
            val file = File(artifact.filePath)
            runCatching {
                if (file.isFile) file.readText(Charsets.UTF_8) else artifact.htmlContent
            }.getOrElse { artifact.htmlContent }
        }
        resolved = ResolvedPreview(source, content, (resolved?.revision ?: 0) + 1)
        if (content.isBlank()) {
            errorDetail = "Conteúdo da prévia indisponível."
            loadState = PreviewLoadState.FAILED
        }
    }
    PreviewLoadingTimeout(artifact.id, reloadNonce, loadState) {
        loadState = PreviewLoadState.FAILED
        errorDetail = "A prévia demorou mais que o esperado para concluir."
    }
    PreviewDialogLayout(
        artifact, resolved?.html, loadState, errorDetail, resolved?.revision ?: 0,
        onLoadState = { if (resolved?.source == source) loadState = it },
        onError = { if (resolved?.source == source) errorDetail = it },
        onReload = { errorDetail = ""; loadState = PreviewLoadState.INITIALIZING; reloadNonce++ },
        currentLoadState = { if (resolved?.source == source) loadState else PreviewLoadState.CANCELLED }, onDismiss = onDismiss,
        onOpenBrowser = { openArtifactInExternalBrowser(context, artifact, resolved?.takeIf { it.source == source }?.html ?: artifact.htmlContent, onActionMessage) },
    )
}

private data class ResolvedPreview(val source: Triple<String, String, Int>, val html: String, val revision: Int)
