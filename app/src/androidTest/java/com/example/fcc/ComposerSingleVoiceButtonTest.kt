package com.example.fcc

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.example.fcc.ui.components.FluidChatComposer
import com.example.ui.theme.FccTheme
import org.junit.Rule
import org.junit.Test

class ComposerSingleVoiceButtonTest {
    @get:Rule val compose = createComposeRule()

    @Test fun emptyComposerHasOneVoiceButtonAndTextReplacesItWithSend() {
        val draft = mutableStateOf("")
        compose.setContent {
            FccTheme(darkTheme = true) {
                FluidChatComposer(
                    draft = draft.value, onDraftChange = { draft.value = it },
                    pendingAttachment = null, isPreparingImage = false,
                    isStreaming = false, onPickImage = {}, onRemoveImage = {},
                    onSend = {}, onStop = {},
                )
            }
        }
        compose.onNodeWithTag("composer_voice_start").assertExists()
        compose.onNodeWithTag("composer_mic_button").assertDoesNotExist()
        compose.onNodeWithTag("chat_send_button").assertDoesNotExist()
        compose.runOnIdle { draft.value = "Teste" }
        compose.onNodeWithTag("chat_send_button").assertExists()
        compose.onNodeWithTag("composer_voice_start").assertDoesNotExist()
        compose.runOnIdle { draft.value = "" }
        compose.onNodeWithTag("composer_voice_start").assertExists()
        compose.onNodeWithTag("composer_mic_button").assertDoesNotExist()
    }
}
