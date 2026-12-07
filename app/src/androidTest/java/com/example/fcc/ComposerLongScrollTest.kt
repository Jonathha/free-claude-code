package com.example.fcc

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.swipe
import androidx.compose.ui.text.TextRange
import com.example.fcc.ui.components.ComposerBasicTextField
import com.example.ui.theme.FccTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ComposerLongScrollTest {
    @get:Rule val compose = createComposeRule()

    @Test fun longPressThenScrollInBothDirectionsDoesNotJumpBackOrLoseText() {
        val text = (1..60).joinToString("\n") { "Linha $it com várias palavras" }
        val editor = TextFieldState(text, TextRange.Zero)
        val scroll = ScrollState(0)
        compose.setContent {
            FccTheme(darkTheme = true) {
                ComposerBasicTextField(editor = editor, onFocusChanged = {}, scrollState = scroll)
            }
        }
        val field = compose.onNodeWithTag("chat_composer_input")
        compose.runOnIdle { assertTrue(scroll.maxValue > 0) }
        field.performTouchInput { longClick(center) }
        val before = compose.runOnIdle { scroll.value }
        field.performTouchInput {
            swipe(Offset(width * 0.9f, height * 0.85f), Offset(width * 0.9f, height * 0.15f), 600)
        }
        val afterUp = compose.runOnIdle { scroll.value }
        assertTrue("Must scroll toward later lines", afterUp > before)
        field.performTouchInput {
            swipe(Offset(width * 0.9f, height * 0.15f), Offset(width * 0.9f, height * 0.85f), 600)
        }
        val afterDown = compose.runOnIdle { scroll.value }
        assertTrue("Must scroll toward earlier lines", afterDown < afterUp)
        compose.runOnIdle { assertEquals(text, editor.text.toString()) }
    }
}
