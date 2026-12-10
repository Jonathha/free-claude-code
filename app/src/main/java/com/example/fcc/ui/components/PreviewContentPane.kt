package com.example.fcc.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import com.example.ui.theme.LocalFccColors

@Composable
internal fun PreviewContentPane(
    html: String?, artifactId: String, loadState: PreviewLoadState, errorDetail: String, reloadNonce: Int,
    onLoadState: (PreviewLoadState) -> Unit, onError: (String) -> Unit, onReload: () -> Unit,
    currentLoadState: () -> PreviewLoadState,
    modifier: Modifier,
) {
    Box(modifier.fillMaxWidth().background(LocalFccColors.current.panel)) {
        if (!html.isNullOrBlank()) {
            key(artifactId) {
                PreviewWebView(html, artifactId, reloadNonce, currentLoadState, onLoadState, onError, Modifier.fillMaxSize())
            }
        }
        AnimatedVisibility(
            visible = loadState in setOf(PreviewLoadState.INITIALIZING, PreviewLoadState.LOADING, PreviewLoadState.PROCESSING),
            enter = fadeIn(tween(120)), exit = fadeOut(tween(220)),
        ) { PreviewLoadingOverlay() }
        if (loadState == PreviewLoadState.FAILED) {
            PreviewFailedView(errorDetail.ifBlank { "Não foi possível renderizar esta prévia." }, onReload)
        }
    }
}
