package com.example.fcc

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.fcc.ui.components.FluidChatComposer
import com.example.ui.theme.FccTheme
import org.junit.Rule
import org.junit.Test

class ComposerLongPasteTest {
    @get:Rule val compose = createComposeRule()

    @Test fun multilinePasteKeepsTextAndClosesModelPickerOnBlur() {
        val draft = mutableStateOf("")
        val longText = (1..18).joinToString("\n") { "Linha $it de texto colado." }
        var clearFocus: (() -> Unit)? = null
        compose.setContent {
            val focusManager = LocalFocusManager.current
            clearFocus = { focusManager.clearFocus(force = true) }
            FccTheme(darkTheme = true) {
                FluidChatComposer(
                    draft = draft.value, onDraftChange = { draft.value = it },
                    pendingAttachment = null, isPreparingImage = false,
                    isStreaming = false, onPickImage = {}, onRemoveImage = {},
                    onSend = {}, onStop = {}, modelLabel = "DeepSeek",
                )
            }
        }

        compose.onNodeWithTag("chat_composer_input").performClick()
        compose.onNodeWithTag("chat_composer_input").performTextInput(longText)
        compose.onNodeWithTag("chat_composer_input").assertTextEquals(longText)
        compose.onNodeWithTag("composer_model_chip").assertExists()
        compose.runOnIdle { clearFocus?.invoke() }
        compose.onNodeWithTag("composer_model_chip").assertDoesNotExist()
        compose.onNodeWithTag("chat_composer_input").assertTextEquals(longText)
        compose.onNodeWithTag("chat_send_button").assertExists()
        compose.onNodeWithTag("chat_composer_input").performClick()
        compose.onNodeWithTag("composer_model_chip").assertExists()
    }
}
