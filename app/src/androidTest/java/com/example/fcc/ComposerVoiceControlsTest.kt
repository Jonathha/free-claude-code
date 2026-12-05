package com.example.fcc

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.fcc.ui.components.FluidChatComposer
import com.example.ui.theme.FccTheme
import org.junit.Rule
import org.junit.Test

class ComposerVoiceControlsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun voiceModeReplacesEmptySendAndRestoresControls() {
        val listening = mutableStateOf(false)
        compose.setContent {
            FccTheme(darkTheme = true) {
                FluidChatComposer(
                    draft = "", onDraftChange = {}, pendingAttachment = null,
                    isPreparingImage = false, isStreaming = false,
                    isVoiceListening = listening.value, voiceLevel = 0.42f,
                    onToggleVoice = { listening.value = !listening.value },
                    onCancelVoice = { listening.value = false },
                    onSendVoice = { listening.value = false },
                    onPickImage = {}, onRemoveImage = {}, onSend = {}, onStop = {},
                )
            }
        }
        compose.onNodeWithTag("composer_voice_start").assertExists().performClick()
        compose.onNodeWithTag("composer_voice_waveform").assertExists()
        compose.onNodeWithTag("composer_voice_cancel").assertExists()
        compose.onNodeWithTag("composer_voice_stop").assertExists().performClick()
        compose.onNodeWithTag("composer_voice_start").assertExists().performClick()
        compose.onNodeWithTag("composer_voice_cancel").performClick()
        compose.onNodeWithTag("composer_voice_waveform").assertDoesNotExist()
        compose.onNodeWithTag("composer_voice_start").assertExists()
    }
}
