package com.example.fcc

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.example.fcc.ui.screens.ChatMessageMenu
import com.example.ui.theme.FccTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChatMessageMenuPressTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun cancelledHoldDoesNothingAndReleaseExecutesOnlyItsOption() {
        val actions = mutableListOf<String>()
        compose.setContent {
            FccTheme {
                Box(Modifier.size(72.dp)) {
                    ChatMessageMenu(
                        hasText = true,
                        onDismiss = { actions += "dismiss" },
                        onCopy = { actions += "copy" },
                        onSelect = { actions += "select" },
                        onEdit = { actions += "edit" },
                    )
                }
            }
        }

        compose.onNodeWithText("Copiar mensagem").performTouchInput { down(center) }
        compose.runOnIdle { assertEquals(emptyList<String>(), actions) }
        compose.onNodeWithText("Copiar mensagem").performTouchInput {
            advanceEventTime(650)
            cancel()
        }
        compose.runOnIdle { assertEquals(emptyList<String>(), actions) }

        compose.onNodeWithText("Selecionar texto").performTouchInput { down(center) }
        compose.runOnIdle { assertEquals(emptyList<String>(), actions) }
        compose.onNodeWithText("Selecionar texto").performTouchInput {
            advanceEventTime(650)
            up()
        }
        compose.runOnIdle { assertEquals(listOf("dismiss", "select"), actions) }
    }
}
