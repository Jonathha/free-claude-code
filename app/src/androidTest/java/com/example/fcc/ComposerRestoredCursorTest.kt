package com.example.fcc

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.fcc.ui.components.FluidChatComposer
import com.example.ui.theme.FccTheme
import org.junit.Rule
import org.junit.Test

class ComposerRestoredCursorTest {
    @get:Rule val compose = createComposeRule()

    @Test fun restoredDraftInsertsTextAtEnd() {
        val draft = mutableStateOf("Mensagem restaurada")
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
        compose.onNodeWithTag("chat_composer_input").performClick()
        compose.onNodeWithTag("chat_composer_input").performTextInput("!")
        compose.onNodeWithTag("chat_composer_input").assertTextEquals("Mensagem restaurada!")
    }
}
