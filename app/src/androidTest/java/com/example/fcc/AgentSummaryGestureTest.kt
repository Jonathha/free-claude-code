package com.example.fcc

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.fcc.agent.AgentPhase
import com.example.fcc.agent.AgentStepRecord
import com.example.fcc.agent.AgentStepStatus
import com.example.fcc.ui.components.AgentSummaryBottomSheet
import com.example.ui.theme.FccTheme
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class AgentSummaryGestureTest {
    @get:Rule val compose = createComposeRule()

    @Test fun headerExpandsButReversingAListGestureDoesNotDismiss() {
        val shown = mutableStateOf(true)
        var screenHeightDp = 0
        val steps = List(60) { index ->
            AgentStepRecord(id = "step$index", title = "Etapa $index", detail = "Atividade concluída",
                status = AgentStepStatus.DONE)
        }
        compose.setContent {
            screenHeightDp = LocalConfiguration.current.screenHeightDp
            FccTheme(darkTheme = true) {
                if (shown.value) AgentSummaryBottomSheet(steps, AgentPhase.COMPLETED, "", false) {
                    shown.value = false
                }
            }
        }
        compose.runOnIdle { assumeTrue("Expansion requires a normal-height test viewport", screenHeightDp >= 440) }
        val sheet = compose.onNodeWithTag("agent_summary_sheet")
        val before = sheet.getUnclippedBoundsInRoot().height
        compose.onNodeWithTag("agent_summary_handle").performTouchInput {
            swipe(center, center - Offset(0f, height * 0.85f), durationMillis = 280)
        }
        compose.waitForIdle()
        assertTrue(sheet.getUnclippedBoundsInRoot().height > before)

        val list = compose.onNodeWithTag("agent_summary_timeline")
        list.performScrollToIndex(24)
        list.performTouchInput {
            down(Offset(width * 0.5f, height * 0.6f))
            moveBy(Offset(0f, -height * 0.28f))
            advanceEventTime(140)
            moveBy(Offset(0f, height * 0.42f))
            up()
        }
        sheet.assertIsDisplayed()
        compose.onNodeWithContentDescription("Fechar resumo").performClick()
        sheet.assertDoesNotExist()
    }

    @Test fun shortSummaryOpensNearHalfAndCanExpand() {
        var screenHeightDp = 0
        compose.setContent {
            screenHeightDp = LocalConfiguration.current.screenHeightDp
            FccTheme(darkTheme = true) {
                AgentSummaryBottomSheet(
                    listOf(AgentStepRecord(title = "Etapa simples", status = AgentStepStatus.DONE)),
                    AgentPhase.COMPLETED, "", false, onDismiss = {},
                )
            }
        }
        compose.onNodeWithText("Etapa simples").assertIsDisplayed()
        compose.runOnIdle { assumeTrue(screenHeightDp >= 440) }
        val sheet = compose.onNodeWithTag("agent_summary_sheet")
        val before = sheet.getUnclippedBoundsInRoot().height.value
        assertTrue(before >= screenHeightDp * 0.40f && before <= screenHeightDp * 0.55f)
        compose.onNodeWithTag("agent_summary_handle").performTouchInput {
            swipe(center, center - Offset(0f, height * 0.85f), durationMillis = 280)
        }
        compose.waitForIdle()
        assertTrue(sheet.getUnclippedBoundsInRoot().height.value > before)
    }
}
