package com.example

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.example.fcc.voice.VoiceDictationController

@Composable
internal fun VoiceErrorEffect(
    controller: VoiceDictationController,
    errorMessage: String?,
    snackbarHostState: SnackbarHostState,
) {
    LaunchedEffect(errorMessage) {
        errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            controller.clearError()
        }
    }
}
