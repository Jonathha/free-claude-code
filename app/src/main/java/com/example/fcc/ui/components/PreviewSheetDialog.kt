package com.example.fcc.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.fcc.agent.PreviewArtifactRecord
import com.example.ui.theme.LocalFccColors
import kotlinx.coroutines.delay
import java.io.File

enum class PreviewLoadState {
    INITIALIZING,
    LOADING,
    PROCESSING,
    READY,
    FAILED,
    CANCELLED,
}

/**
 * Fullscreen HTML/Site Preview Viewer obeying reference visual specs and red exclusion marks:
 * - Header contains ONLY: Close (X) on left, Title centered, Overflow (3 dots) on right.
 *   (No chat bubble icon, no share icon.)
 * - Overflow menu contains ONLY: "Abrir no navegador".
 *   (No "Copiar link", no "Compartilhar".)
 * - Uses genuine WebView lifecycle states with calm dark centered spinner before fading in content.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PreviewSheetDialog(
    artifact: PreviewArtifactRecord,
    onDismiss: () -> Unit,
    onActionMessage: (String) -> Unit = {},
) {
    val colors = LocalFccColors.current
    val context = LocalContext.current

    var loadState by remember(artifact.id) { mutableStateOf(PreviewLoadState.INITIALIZING) }
    var errorDetail by remember(artifact.id) { mutableStateOf("") }
    var reloadNonce by remember(artifact.id) { mutableIntStateOf(0) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val resolvedHtml = remember(artifact.id, artifact.filePath, artifact.htmlContent, reloadNonce) {
        val file = File(artifact.filePath)
        when {
            file.exists() && file.isFile -> runCatching { file.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
            else -> artifact.htmlContent
        }
    }

    // Timeout guard so a stalled page never remains in infinite loading
    LaunchedEffect(artifact.id, reloadNonce, loadState) {
        if (loadState == PreviewLoadState.INITIALIZING ||
            loadState == PreviewLoadState.LOADING ||
            loadState == PreviewLoadState.PROCESSING
        ) {
            delay(15_000L)
            if (loadState != PreviewLoadState.READY && loadState != PreviewLoadState.FAILED) {
                loadState = PreviewLoadState.FAILED
                errorDetail = "A prévia demorou mais que o esperado para concluir."
            }
        }
    }

    DisposableEffect(artifact.id) {
        onDispose {
            loadState = PreviewLoadState.CANCELLED
            webViewRef?.apply {
                stopLoading()
                loadUrl("about:blank")
                destroy()
            }
            webViewRef = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        Surface(
            color = colors.bg,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("preview_dialog"),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header: X (left) | Title (centered) | 3-dot overflow menu (right)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.panel)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("preview_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Fechar prévia",
                            tint = colors.textStrong,
                        )
                    }

                    Text(
                        text = artifact.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = colors.textStrong,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                            .testTag("preview_header_title"),
                    )

                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("preview_more_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Mais opções da prévia",
                                tint = colors.textStrong,
                            )
                        }

                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            containerColor = colors.panelStrong,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, colors.lineStrong),
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Abrir no navegador",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textStrong,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.OpenInBrowser,
                                        contentDescription = null,
                                        tint = colors.textStrong,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    openArtifactInExternalBrowser(
                                        context = context,
                                        artifact = artifact,
                                        htmlFallback = resolvedHtml,
                                        onError = onActionMessage,
                                    )
                                },
                                modifier = Modifier.testTag("preview_open_browser_item"),
                            )
                        }
                    }
                }

                HorizontalDivider(color = colors.line)

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(colors.panel),
                ) {
                    if (resolvedHtml.isBlank()) {
                        PreviewFailedView(
                            message = "Conteúdo da prévia indisponível.",
                            onRetry = {
                                errorDetail = ""
                                loadState = PreviewLoadState.INITIALIZING
                                reloadNonce++
                            },
                        )
                    } else {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    setBackgroundColor(android.graphics.Color.parseColor("#141414"))
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.loadWithOverviewMode = true
                                    settings.useWideViewPort = true
                                    settings.allowFileAccess = false
                                    settings.allowContentAccess = false
                                    settings.cacheMode = WebSettings.LOAD_NO_CACHE
                                    webChromeClient = object : WebChromeClient() {
                                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                            if (loadState == PreviewLoadState.CANCELLED || loadState == PreviewLoadState.FAILED) return
                                            if (newProgress in 1..79) {
                                                loadState = PreviewLoadState.LOADING
                                            } else if (newProgress in 80..99) {
                                                loadState = PreviewLoadState.PROCESSING
                                            }
                                        }
                                    }
                                    webViewClient = object : WebViewClient() {
                                        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                            if (loadState != PreviewLoadState.CANCELLED) {
                                                loadState = PreviewLoadState.LOADING
                                            }
                                        }

                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            if (loadState != PreviewLoadState.CANCELLED && loadState != PreviewLoadState.FAILED) {
                                                loadState = PreviewLoadState.READY
                                            }
                                        }

                                        override fun onReceivedError(
                                            view: WebView?,
                                            request: WebResourceRequest?,
                                            error: WebResourceError?,
                                        ) {
                                            if (request?.isForMainFrame == true && loadState != PreviewLoadState.CANCELLED) {
                                                loadState = PreviewLoadState.FAILED
                                                errorDetail = error?.description?.toString() ?: "Erro ao carregar prévia."
                                            }
                                        }
                                    }
                                    webViewRef = this
                                    loadState = PreviewLoadState.LOADING
                                    loadDataWithBaseURL(
                                        "https://preview.local/",
                                        resolvedHtml,
                                        "text/html",
                                        "UTF-8",
                                        null,
                                    )
                                }
                            },
                            update = { view ->
                                val tagKey = "${artifact.id}:$reloadNonce"
                                if (view.tag != tagKey) {
                                    view.tag = tagKey
                                    loadState = PreviewLoadState.LOADING
                                    view.loadDataWithBaseURL(
                                        "https://preview.local/",
                                        resolvedHtml,
                                        "text/html",
                                        "UTF-8",
                                        null,
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    // Calm centered spinner overlay matching reference screenshot while initializing/loading/processing
                    AnimatedVisibility(
                        visible = loadState == PreviewLoadState.INITIALIZING ||
                            loadState == PreviewLoadState.LOADING ||
                            loadState == PreviewLoadState.PROCESSING,
                        enter = fadeIn(tween(120)),
                        exit = fadeOut(tween(220)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(colors.panel)
                                .testTag("preview_loading_overlay"),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                color = colors.muted,
                                strokeWidth = 2.2.dp,
                            )
                        }
                    }

                    if (loadState == PreviewLoadState.FAILED) {
                        PreviewFailedView(
                            message = errorDetail.ifBlank { "Não foi possível renderizar esta prévia." },
                            onRetry = {
                                errorDetail = ""
                                loadState = PreviewLoadState.INITIALIZING
                                reloadNonce++
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewFailedView(
    message: String,
    onRetry: () -> Unit,
) {
    val colors = LocalFccColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.panel)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.muted,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = colors.panelStrong),
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("Tentar novamente", color = colors.textStrong)
            }
        }
    }
}

private fun openArtifactInExternalBrowser(
    context: android.content.Context,
    artifact: PreviewArtifactRecord,
    htmlFallback: String,
    onError: (String) -> Unit,
) {
    runCatching {
        val targetFile = File(artifact.filePath).let { f ->
            if (f.exists() && f.isFile) f
            else {
                val previewsDir = File(context.filesDir, "workspace/previews").apply { mkdirs() }
                File(previewsDir, "preview_${artifact.id.take(8)}.html").apply {
                    writeText(htmlFallback, Charsets.UTF_8)
                }
            }
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            targetFile,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "text/html")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Abrir no navegador"))
    }.onFailure { err ->
        onError(err.message ?: "Nenhum navegador compatível encontrado.")
    }
}
