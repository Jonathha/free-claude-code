package com.example

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fcc.voice.VoiceDictationController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun rememberVoiceBinding(
    scope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
): VoiceBinding {
    val context = LocalContext.current
    var pendingDraft by remember { mutableStateOf("") }
    val controller = remember(context) { VoiceDictationController(context) }
    val voiceState by controller.state.collectAsStateWithLifecycle()
    DisposableEffect(controller) {
        onDispose { controller.destroy() }
    }
    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            controller.startListening(pendingDraft)
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Permissão de microfone necessária para falar.")
            }
        }
    }
    VoiceErrorEffect(controller, voiceState.errorMessage, snackbarHostState)
    val onToggle = createVoiceToggle(
        context = context,
        controller = controller,
        launcher = micLauncher,
        onPendingDraft = { pendingDraft = it },
        isListening = { voiceState.isListening },
    )
    return VoiceBinding(
        controller = controller,
        liveText = voiceState.liveText,
        isListening = voiceState.isListening,
        voiceLevel = voiceState.voiceLevel,
        onToggle = onToggle,
        onManualEdit = { edited -> controller.pauseForManualEdit(edited) },
    )
}
