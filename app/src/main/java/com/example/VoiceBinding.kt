package com.example

import com.example.fcc.voice.VoiceDictationController

internal class VoiceBinding(
    val controller: VoiceDictationController,
    val liveText: String?,
    val isListening: Boolean,
    val voiceLevel: Float,
    val onToggle: (String) -> Unit,
    val onManualEdit: (String) -> Unit,
)
