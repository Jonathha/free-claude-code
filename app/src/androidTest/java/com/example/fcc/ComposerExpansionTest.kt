package com.example.fcc

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.fcc.ui.components.FluidChatComposer
import com.example.ui.theme.FccTheme
import org.junit.Assert.assertEquals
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

    @Test fun modelChipShowsCurrentEffortAndPreservesDraftWhenOpened() {
        val draft = mutableStateOf("Mensagem preservada")
        val effort = mutableStateOf("Médio")
        var opened = 0
        compose.setContent {
            FccTheme(darkTheme = true) {
                FluidChatComposer(
                    draft = draft.value, onDraftChange = { draft.value = it },
                    pendingAttachment = null, isPreparingImage = false,
                    isStreaming = false, onPickImage = {}, onRemoveImage = {},
                    onSend = {}, onStop = {}, modelLabel = "GPT-6.2",
                    modelEffortLabel = effort.value, onOpenModelPicker = { opened++ },
                )
            }
        }
        compose.onNodeWithTag("chat_composer_input").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("GPT-6.2", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Médio", useUnmergedTree = true).assertExists()
        compose.runOnIdle { effort.value = "Alto" }
        compose.onNodeWithText("Alto", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("composer_model_chip").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("composer_model_chip").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(1, opened)
            assertEquals("Mensagem preservada", draft.value)
        }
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
