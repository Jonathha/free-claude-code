package com.example.fcc.ui.components

import android.annotation.SuppressLint
import android.webkit.WebView
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.example.fcc.agent.PreviewArtifactRecord
import java.io.File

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
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val resolvedHtml = remember(artifact.id, artifact.filePath, artifact.htmlContent, reloadNonce) {
        val file = File(artifact.filePath)
        when {
            file.exists() && file.isFile -> runCatching { file.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
            else -> artifact.htmlContent
        }
    }
    PreviewLoadingTimeout(artifact.id, reloadNonce, loadState) {
        loadState = PreviewLoadState.FAILED
        errorDetail = "A prévia demorou mais que o esperado para concluir."
    }
    PreviewWebViewCleanup(artifact.id, { webViewRef }, onCancelled = { loadState = PreviewLoadState.CANCELLED }) {
        webViewRef = null
    }
    PreviewDialogLayout(
        artifact, resolvedHtml, loadState, errorDetail, reloadNonce,
        onLoadState = { loadState = it }, onError = { errorDetail = it },
        onReload = { errorDetail = ""; loadState = PreviewLoadState.INITIALIZING; reloadNonce++ },
        onWebView = { webViewRef = it }, currentLoadState = { loadState }, onDismiss = onDismiss,
        onOpenBrowser = { openArtifactInExternalBrowser(context, artifact, resolvedHtml, onActionMessage) },
    )
}
