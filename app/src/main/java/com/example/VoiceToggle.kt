package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.result.ActivityResultLauncher
import androidx.core.content.ContextCompat
import com.example.fcc.voice.VoiceDictationController

internal fun createVoiceToggle(
    context: Context,
    controller: VoiceDictationController,
    launcher: ActivityResultLauncher<String>,
    onPendingDraft: (String) -> Unit,
    isListening: () -> Boolean,
): (String) -> Unit = { currentDraft ->
    if (isListening()) {
        controller.stopListening()
    } else {
        val micGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (micGranted) {
            controller.startListening(currentDraft)
        } else {
            onPendingDraft(currentDraft)
            launcher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}
