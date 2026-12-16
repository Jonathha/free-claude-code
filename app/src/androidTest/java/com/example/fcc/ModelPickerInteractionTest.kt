package com.example.fcc

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ReasoningPreference
import com.example.fcc.ui.components.ClaudeModelPickerDialog
import com.example.ui.theme.FccTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ModelPickerInteractionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun effortSelectionIsRetainedWhenModelChanges() {
        val config = mutableStateOf(FccConfig(
            model = "openai/gpt-6.2",
            discoveredModels = mapOf("openai" to listOf("gpt-6.2", "gpt-6.0-luna", "gpt-5.6")),
            reasoningPolicy = ReasoningPreference.MEDIUM,
        ))
        val opened = mutableStateOf(true)
        var selections = 0
        compose.setContent {
            FccTheme(darkTheme = true) {
                if (opened.value) {
                    ClaudeModelPickerDialog(
                        config = config.value,
                        onDismiss = { opened.value = false },
                        onSelect = { model, effort ->
                            selections++
                            config.value = config.value.copy(model = model, reasoningPolicy = effort)
                        },
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Esforço").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Análises e verificações aprofundadas").assertExists()
        compose.onNodeWithText("Alto").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Selecionar modelo").assertExists()
        compose.onNodeWithText("Alto").assertExists()
        compose.onNodeWithText("GPT-6.0 Luna").performClick()
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(2, selections)
            assertEquals(ReasoningPreference.HIGH, config.value.reasoningPolicy)
            assertEquals("openai/gpt-6.0-luna", config.value.model)
            assertEquals(false, opened.value)
        }
    }

    @Test fun shortDeepSeekListKeepsHeaderAndActionsWithinCompactBody() {
        compose.setContent {
            FccTheme(darkTheme = true) {
                ClaudeModelPickerDialog(
                    config = FccConfig(model = "deepseek_web/deepseek-chat"),
                    onDismiss = {},
                    onSelect = { _, _ -> },
                )
            }
        }
        compose.onNodeWithText("Selecionar modelo").assertIsDisplayed()
        compose.onNodeWithContentDescription("Fechar").assertIsDisplayed()
        compose.onNodeWithText("Mais modelos").assertIsDisplayed()
        assertTrue(compose.onNodeWithTag("model_picker_body").getUnclippedBoundsInRoot().height <= 380.dp)
    }
}
