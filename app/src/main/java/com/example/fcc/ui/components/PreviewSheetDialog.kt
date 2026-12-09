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
    var resolvedHtml by remember(artifact.id, artifact.filePath, artifact.htmlContent, reloadNonce) {
        mutableStateOf<String?>(null)
    }
    LaunchedEffect(artifact.id, artifact.filePath, artifact.htmlContent, reloadNonce) {
        val content = withContext(Dispatchers.IO) {
            val file = File(artifact.filePath)
            runCatching {
                if (file.isFile) file.readText(Charsets.UTF_8) else artifact.htmlContent
            }.getOrElse { artifact.htmlContent }
        }
        resolvedHtml = content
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
        artifact, resolvedHtml, loadState, errorDetail, reloadNonce,
        onLoadState = { loadState = it }, onError = { errorDetail = it },
        onReload = { errorDetail = ""; loadState = PreviewLoadState.INITIALIZING; reloadNonce++ },
        currentLoadState = { loadState }, onDismiss = onDismiss,
        onOpenBrowser = { openArtifactInExternalBrowser(context, artifact, resolvedHtml ?: artifact.htmlContent, onActionMessage) },
    )
}
