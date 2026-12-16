package com.example.fcc

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.example.fcc.ui.ChatConversationSummary
import com.example.fcc.ui.components.SidebarConversationRow
import com.example.ui.theme.FccTheme
import java.text.SimpleDateFormat
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SidebarConversationGestureTest {
    @get:Rule val compose = createComposeRule()

    @Test fun tapOpensChatAndLongPressOnlyOpensActions() {
        val conversation = mutableStateOf(ChatConversationSummary("test", "Minha conversa", 0L, 2))
        val menu = mutableStateOf(false)
        var opened = 0
        var renamed = 0
        var deleteRequests = 0
        compose.setContent {
            FccTheme(darkTheme = true) {
                Box(Modifier.width(300.dp)) {
                    SidebarConversationRow(
                        conv = conversation.value,
                        rowWidth = 300.dp,
                        isActive = false,
                        dateFmt = SimpleDateFormat("dd/MM HH:mm", Locale.ROOT),
                        onSelectConversation = { opened++ },
                        menuOpen = menu.value,
                        onShowMenu = { menu.value = true },
                        onDismissMenu = { menu.value = false },
                        onTogglePin = {
                            menu.value = false
                            conversation.value = conversation.value.copy(isPinned = !conversation.value.isPinned)
                        },
                        onRename = { menu.value = false; renamed++ },
                        onDelete = { menu.value = false; deleteRequests++ },
                    )
                }
            }
        }
        val row = compose.onNodeWithTag("sidebar_conversation_test")
        row.performClick()
        compose.runOnIdle { assertEquals(1, opened) }
        compose.onNodeWithText("Fixar").assertDoesNotExist()

        row.performTouchInput { longClick() }
        compose.onNodeWithText("Fixar").assertIsDisplayed()
        compose.onNodeWithText("Renomear").assertIsDisplayed()
        compose.onNodeWithText("Excluir").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(1, opened)
            assertEquals(0, deleteRequests)
        }
        compose.onNodeWithText("Fixar").performClick()
        compose.waitForIdle()
        row.performTouchInput { longClick() }
        compose.onNodeWithText("Desafixar").assertIsDisplayed().performClick()
        compose.waitForIdle()
        row.performTouchInput { longClick() }
        compose.onNodeWithText("Renomear").performClick()
        compose.waitForIdle()
        row.performTouchInput { longClick() }
        compose.onNodeWithText("Excluir").performClick()
        compose.runOnIdle {
            assertEquals(1, opened)
            assertEquals(1, renamed)
            assertEquals(1, deleteRequests)
            assertEquals(false, conversation.value.isPinned)
        }
    }
}
