package com.example.fcc

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.fcc.ui.components.FluidChatComposer
import com.example.ui.theme.FccTheme
import org.junit.Rule
import org.junit.Test

class ComposerCollapseTest {
    @get:Rule val compose = createComposeRule()

    @Test fun closingFocusCollapsesEvenWithSavedDraft() {
        val draft = mutableStateOf("Mensagem preservada")
        var closeFocus: (() -> Unit)? = null
        compose.setContent {
            val focusManager = LocalFocusManager.current
            closeFocus = { focusManager.clearFocus(force = true) }
            FccTheme(darkTheme = true) {
                FluidChatComposer(
                    draft = draft.value, onDraftChange = { draft.value = it },
                    pendingAttachment = null, isPreparingImage = false,
                    isStreaming = false, onPickImage = {}, onRemoveImage = {},
                    onSend = {}, onStop = {}, modelLabel = "DeepSeek",
                )
            }
        }
        compose.onNodeWithTag("composer_model_chip").assertDoesNotExist()
        compose.onNodeWithTag("chat_composer_input").performClick()
        compose.onNodeWithTag("composer_model_chip").assertExists()
        compose.runOnIdle { closeFocus?.invoke() }
        compose.waitForIdle()
        compose.onNodeWithTag("composer_model_chip").assertDoesNotExist()
        compose.onNodeWithTag("chat_composer_input").assertExists()
        compose.onNodeWithTag("chat_send_button").assertExists()
    }
}
