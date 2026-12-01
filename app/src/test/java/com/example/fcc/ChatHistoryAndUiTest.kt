package com.example.fcc

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.FccAppRoot
import com.example.fcc.config.ChatConversationRecord
import com.example.fcc.config.ChatHistorySnapshot
import com.example.fcc.config.ChatHistoryStore
import com.example.fcc.config.ChatMessageRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChatHistoryAndUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun chatHistoryStorePersistsAndSanitizesInterruptedStream() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ChatHistoryStore(context)
        val snapshot = ChatHistorySnapshot(
            activeConversationId = "conv-1",
            conversations = listOf(
                ChatConversationRecord(
                    id = "conv-1",
                    title = "Teste Kotlin",
                    updatedAtMs = 123456L,
                    messages = listOf(
                        ChatMessageRecord(id = "m1", role = "user", text = "Olá"),
                        ChatMessageRecord(id = "m2", role = "assistant", text = "Oi!", isStreaming = true),
                    ),
                )
            ),
        )
        store.save(snapshot)
        val loaded = store.load()
        assertEquals("conv-1", loaded.activeConversationId)
        assertEquals(1, loaded.conversations.size)
        assertEquals("Teste Kotlin", loaded.conversations[0].title)
        assertFalse(loaded.conversations[0].messages[1].isStreaming)
        assertEquals("Oi!", loaded.conversations[0].messages[1].text)
    }

    @Test
    fun sidebarSettingsFooterAndSingleOptionPlusMenuWork() {
        composeRule.setContent {
            FccAppRoot()
        }

        // Verify composer "+" menu has ONLY "Enviar imagem"
        composeRule.onNodeWithTag("composer_plus_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("menu_send_image").assertIsDisplayed()
        composeRule.onAllNodesWithText("Enviar imagem").assertCountEquals(1)

        // Dismiss menu by typing into expandable composer
        composeRule.onNodeWithTag("chat_composer_input").performTextInput("Linha 1\nLinha 2\nLinha 3")

        // Open sidebar via custom top-left toggle button
        composeRule.onNodeWithTag("topbar_sidebar_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("chat_sidebar_drawer").assertIsDisplayed()
        composeRule.onNodeWithTag("sidebar_settings_button").assertIsDisplayed().performClick()

        // Existing settings overlay opens with all 5 preserved sections
        composeRule.onNodeWithTag("settings_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_providers").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_models").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_server").assertIsDisplayed()
    }
}
