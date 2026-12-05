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

class ComposerExpansionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun focusExpandsExistingInputWithoutReplacingControls() {
        val draft = mutableStateOf("")
        compose.setContent {
            FccTheme(darkTheme = true) {
                FluidChatComposer(
                    draft = draft.value, onDraftChange = { draft.value = it },
                    pendingAttachment = null, isPreparingImage = false,
                    isStreaming = false, onPickImage = {}, onRemoveImage = {},
                    onSend = {}, onStop = {}, modelLabel = "DeepSeek",
                )
            }
        }
        compose.onNodeWithTag("chat_composer_input").assertExists()
        compose.onNodeWithTag("composer_model_chip").assertDoesNotExist()
        compose.onNodeWithTag("chat_composer_input").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("chat_composer_input").assertExists()
        compose.onNodeWithTag("composer_model_chip").assertExists()
    }

    @Test fun emptyComposerShowsOnlyOneVoiceButtonAndTextShowsSend() {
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

    @Test fun streamingKeepsStopButtonAndHidesVoiceStart() {
        compose.setContent {
            FccTheme(darkTheme = true) {
                FluidChatComposer(
                    draft = "", onDraftChange = {}, pendingAttachment = null,
                    isPreparingImage = false, isStreaming = true,
                    onPickImage = {}, onRemoveImage = {}, onSend = {}, onStop = {},
                )
            }
        }
        compose.onNodeWithTag("chat_stop_button").assertExists()
        compose.onNodeWithTag("composer_voice_start").assertDoesNotExist()
    }
}
