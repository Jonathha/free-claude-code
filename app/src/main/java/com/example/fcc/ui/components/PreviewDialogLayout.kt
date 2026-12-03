package com.example.fcc.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.fcc.agent.PreviewArtifactRecord
import com.example.ui.theme.LocalFccColors

@Composable
internal fun PreviewDialogLayout(
    artifact: PreviewArtifactRecord, html: String, loadState: PreviewLoadState, errorDetail: String, reloadNonce: Int,
    onLoadState: (PreviewLoadState) -> Unit, onError: (String) -> Unit, onReload: () -> Unit,
    onWebView: (android.webkit.WebView) -> Unit, currentLoadState: () -> PreviewLoadState,
    onDismiss: () -> Unit, onOpenBrowser: () -> Unit,
) {
    val colors = LocalFccColors.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true, dismissOnClickOutside = false)) {
        Surface(color = colors.bg, modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().testTag("preview_dialog")) {
            Column(Modifier.fillMaxSize()) {
                PreviewDialogHeader(artifact.title, onDismiss, onOpenBrowser)
                HorizontalDivider(color = colors.line)
                PreviewContentPane(
                    html, artifact.id, loadState, errorDetail, reloadNonce, onLoadState, onError, onReload,
                    onWebView, currentLoadState, Modifier.weight(1f),
                )
            }
        }
    }
}
