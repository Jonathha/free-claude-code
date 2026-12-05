package com.example.fcc

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.example.fcc.ui.components.FluidChatComposer
import com.example.ui.theme.FccTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ComposerCompactOverflowTest {
    @get:Rule val compose = createComposeRule()

    @Test fun longSingleLineDoesNotRemainClippedOnBlur() {
        val draft = mutableStateOf("Oi")
        compose.setContent {
            FccTheme(darkTheme = true) {
                Box(modifier = Modifier.width(320.dp)) {
                    FluidChatComposer(
                        draft = draft.value, onDraftChange = { draft.value = it },
                        pendingAttachment = null, isPreparingImage = false,
                        isStreaming = false, onPickImage = {}, onRemoveImage = {},
                        onSend = {}, onStop = {},
                    )
                }
            }
        }
        val compact = compose.onNodeWithTag("composer_input_row")
            .getUnclippedBoundsInRoot().let { it.bottom - it.top }
        compose.runOnIdle { draft.value = "WWWWWWWWWWWWWW" }
        compose.waitForIdle()
        val expanded = compose.onNodeWithTag("composer_input_row")
            .getUnclippedBoundsInRoot().let { it.bottom - it.top }
        assertTrue("Single-line content must not be clipped", expanded > compact)
        compose.runOnIdle { draft.value = "Oi" }
        compose.waitForIdle()
        val restored = compose.onNodeWithTag("composer_input_row")
            .getUnclippedBoundsInRoot().let { it.bottom - it.top }
        assertEquals(compact, restored)
    }
}
