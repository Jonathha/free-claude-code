package com.example.fcc.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay

@Composable
internal fun PreviewLoadingTimeout(artifactId: String, reloadNonce: Int, loadState: PreviewLoadState, onTimeout: () -> Unit) {
    LaunchedEffect(artifactId, reloadNonce, loadState) {
        if (loadState == PreviewLoadState.INITIALIZING || loadState == PreviewLoadState.LOADING || loadState == PreviewLoadState.PROCESSING) {
            delay(15_000L)
            if (loadState != PreviewLoadState.READY && loadState != PreviewLoadState.FAILED) onTimeout()
        }
    }
}
