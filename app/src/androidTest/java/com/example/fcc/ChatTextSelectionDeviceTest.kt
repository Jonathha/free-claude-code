package com.example.fcc

import android.widget.ScrollView
import android.widget.TextView
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.swipeUp
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.espresso.matcher.ViewMatchers.withText
import com.example.fcc.ui.screens.ChatTextSelectionDialog
import com.example.ui.theme.FccTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ChatTextSelectionDeviceTest {
    @get:Rule val compose = createComposeRule()

    @Test fun rendersLiteralSelectableTextAndCanClose() {
        val opened = mutableStateOf(true)
        val text = "Olá 😀 & <script>alert(1)</script>\n  segunda linha"
        compose.setContent {
            FccTheme(darkTheme = true) {
                if (opened.value) ChatTextSelectionDialog(text) { opened.value = false }
            }
        }
        compose.onNodeWithText("Selecionar texto").assertIsDisplayed()
        onView(withText(text)).inRoot(isDialog()).check { view, error ->
            if (error != null) throw error
            val body = view as TextView
            assertTrue(body.isTextSelectable)
            assertEquals(text, body.text.toString())
        }
        compose.onNodeWithContentDescription("Fechar").performClick()
        compose.runOnIdle { assertEquals(false, opened.value) }
    }

    @Test fun longMessageScrollsWithoutMovingHeader() {
        val text = (1..3000).joinToString("\n") { "linha $it" }
        compose.setContent {
            FccTheme(darkTheme = false) {
                ChatTextSelectionDialog(text) {}
            }
        }
        compose.onNodeWithText("Selecionar texto").assertIsDisplayed()
        onView(isAssignableFrom(ScrollView::class.java)).inRoot(isDialog()).check { view, error ->
            if (error != null) throw error
            val scroll = view as ScrollView
            assertTrue(scroll.canScrollVertically(1))
            assertEquals(text, (scroll.getChildAt(0) as TextView).text.toString())
        }.perform(swipeUp())
        compose.onNodeWithText("Selecionar texto").assertIsDisplayed()
    }
}
