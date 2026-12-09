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
import com.example.fcc.agent.AgentPhase
import com.example.fcc.agent.AgentStepIconKind
import com.example.fcc.agent.AgentStepRecord
import com.example.fcc.agent.AgentStepStatus
import com.example.fcc.agent.PreviewArtifactRecord
import com.example.fcc.config.ChatConversationRecord
import com.example.fcc.config.ChatHistorySnapshot
import com.example.fcc.config.ChatHistoryStore
import com.example.fcc.config.ChatMessageRecord
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.toRecord
import com.example.fcc.ui.toUi
import com.example.fcc.ui.components.ChatMarkdownContent
import com.example.fcc.ui.components.PreviewSheetDialog
import com.example.fcc.ui.components.parseChatMarkdown
import com.example.fcc.voice.VoiceDictationController
import com.example.ui.theme.FccTheme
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
    fun chatHistoryStorePersistsAgentStepsPreviewsAndSanitizesInterruptedStream() {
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
                        ChatMessageRecord(
                            id = "m2",
                            role = "assistant",
                            text = "Oi!",
                            isStreaming = true,
                            agentSteps = listOf(
                                AgentStepRecord(
                                    id = "s1",
                                    title = "Executando comando local",
                                    toolName = "run_terminal_command",
                                    status = AgentStepStatus.RUNNING,
                                    iconKind = AgentStepIconKind.TERMINAL,
                                )
                            ),
                            previewArtifacts = listOf(
                                PreviewArtifactRecord(
                                    id = "p1",
                                    title = "Site Aleatório",
                                    filePath = "/tmp/site.html",
                                    htmlContent = "<h1>Ok</h1>",
                                )
                            ),
                        ),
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
        assertEquals(AgentPhase.CANCELLED, loaded.conversations[0].messages[1].toUi().activePhase)
        assertEquals("Oi!", loaded.conversations[0].messages[1].text)
        assertEquals(1, loaded.conversations[0].messages[1].agentSteps.size)
        assertEquals(1, loaded.conversations[0].messages[1].previewArtifacts.size)
    }

    @Test
    fun cancelledAssistantRemainsCancelledAfterHistoryRoundTrip() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ChatHistoryStore(context)
        val cancelled = ChatUiMessage(role = "assistant", text = "Resposta parcial", activePhase = AgentPhase.CANCELLED)
        val completed = ChatUiMessage(role = "assistant", text = "Resposta completa", activePhase = AgentPhase.COMPLETED)
        val interrupted = ChatUiMessage(role = "assistant", text = "", isStreaming = true)
        store.save(ChatHistorySnapshot(conversations = listOf(
            ChatConversationRecord(messages = listOf(cancelled.toRecord(), completed.toRecord(), interrupted.toRecord())),
        )))
        val restored = store.load().conversations.single().messages
        assertEquals(AgentPhase.CANCELLED, restored[0].toUi().activePhase)
        assertEquals(cancelled.text, restored[0].text)
        assertFalse(restored[1].isCancelled)
        assertFalse(restored[1].toUi().activePhase == AgentPhase.CANCELLED)
        assertEquals(AgentPhase.CANCELLED, restored[2].toUi().activePhase)
        assertEquals("(Geração interrompida)", restored[2].text)
    }

    @Test
    fun oldAssistantHistoryIsSanitizedWithoutChangingUserTextOrPublicOffsets() {
        val frame = "<fcc-terminal:old-request>{\"command\":\"pwd\"}</fcc-terminal>"
        val raw = "[[FCC_WORK_BEGIN]]\nnota interna\n[[FCC_WORK_END]]\n" + frame + "\n[[FCC_FINAL]]\nResposta."
        val record = ChatMessageRecord(role = "assistant", text = raw, agentSteps = listOf(
            AgentStepRecord(title = "Conferindo", toolName = "progress_note", textOffset = raw.length),
        ))
        val restored = com.example.fcc.config.sanitizeStoredAssistant(record)
        assertFalse(restored.text.contains("pwd"))
        assertFalse(restored.text.contains("FCC_"))
        assertEquals(true, restored.text.endsWith("Resposta."))
        assertEquals(restored.text.length, restored.agentSteps.single().textOffset)
        val user = record.copy(role = "user")
        assertEquals(user, com.example.fcc.config.sanitizeStoredAssistant(user))
        val code = record.copy(text = "```\n$frame\n```", agentSteps = emptyList())
        assertEquals(code, com.example.fcc.config.sanitizeStoredAssistant(code))
    }

    @Test
    fun sidebarSettingsFooterMicAndSingleOptionPlusMenuWork() {
        composeRule.setContent {
            FccAppRoot()
        }

        // Floating composer shows "+", input field, and live mic button
        composeRule.onNodeWithTag("composer_mic_button").assertIsDisplayed()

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

        // The gear opens app preferences; the technical tabs remain on a separate screen.
        composeRule.onNodeWithTag("settings_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("app_settings_home").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_providers").assertDoesNotExist()
        composeRule.onNodeWithTag("tab_models").assertDoesNotExist()
        composeRule.onNodeWithTag("tab_server").assertDoesNotExist()
    }

    @Test
    fun namedCodeBlockCardRendersTitleAndCopyButton() {
        val sample = """
            Aqui está o código para `MainActivity.kt`:

            ```kotlin:MainActivity.kt
            fun main() {
                println("Olá")
            }
            ```
        """.trimIndent()

        val parsed = parseChatMarkdown(sample)
        assertEquals(2, parsed.size)

        composeRule.setContent {
            FccTheme(darkTheme = true) {
                ChatMarkdownContent(text = sample)
            }
        }

        composeRule.onNodeWithTag("code_block_card").assertIsDisplayed()
        composeRule.onNodeWithText("MainActivity.kt").assertIsDisplayed()
        composeRule.onNodeWithTag("code_block_copy_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Copiado").assertIsDisplayed()
    }

    @Test
    fun previewDialogStrictlyOmitsExcludedActions() {
        val artifact = PreviewArtifactRecord(
            id = "prev-1",
            title = "Site Aleatório",
            filePath = "/tmp/nonexistent_preview.html",
            htmlContent = "<html><body><h1>Olá</h1></body></html>",
        )

        composeRule.setContent {
            FccTheme(darkTheme = true) {
                PreviewSheetDialog(
                    artifact = artifact,
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithTag("preview_close_button").assertIsDisplayed()
        composeRule.onNodeWithText("Site Aleatório").assertIsDisplayed()
        composeRule.onNodeWithTag("preview_more_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("preview_open_browser_item").assertIsDisplayed()

        // Strictly verify red-marked excluded menu actions do not exist
        composeRule.onAllNodesWithText("Copiar link").assertCountEquals(0)
        composeRule.onAllNodesWithText("Compartilhar").assertCountEquals(0)
    }

    @Test
    fun voiceSegmentJoiningPreservesCleanSpacing() {
        assertEquals("Olá mundo", VoiceDictationController.joinSegments("Olá", "mundo"))
        assertEquals("Criar site", VoiceDictationController.joinSegments("", "Criar site"))
        assertEquals("Texto", VoiceDictationController.joinSegments("Texto  ", ""))
    }
}
