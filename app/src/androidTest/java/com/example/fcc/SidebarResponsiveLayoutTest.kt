package com.example.fcc

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.fcc.ui.components.SidebarSettingsFooter
import com.example.ui.theme.FccTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SidebarResponsiveLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test fun footerKeepsControlsInsideAvailableWidthWithLargeFonts() {
        val width = mutableStateOf(272.dp)
        val fontScale = mutableStateOf(1f)
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale.value)) {
                FccTheme(darkTheme = true) {
                    Box(Modifier.width(width.value)) {
                        SidebarSettingsFooter(
                            searchOpen = false,
                            searchQuery = "",
                            onSearchChange = {},
                            onToggleSearch = {},
                            onNewChat = {},
                            onOpenSettings = {},
                        )
                    }
                }
            }
        }
        for (w in listOf(220, 272, 300, 320)) {
            for (scale in listOf(1f, 1.3f, 2f)) {
                compose.runOnIdle {
                    width.value = w.dp
                    fontScale.value = scale
                }
                compose.waitForIdle()
                val settings = compose.onNodeWithTag("sidebar_settings_button").assertIsDisplayed()
                    .getUnclippedBoundsInRoot()
                val search = compose.onNodeWithTag("sidebar_search_capsule").assertIsDisplayed()
                    .getUnclippedBoundsInRoot()
                val newChat = compose.onNodeWithTag("sidebar_new_chat_button").assertIsDisplayed()
                    .getUnclippedBoundsInRoot()
                assertTrue(settings.right <= search.left)
                assertTrue(search.right <= newChat.left)
                assertTrue(newChat.right - settings.left <= w.dp)
                val labels = compose.onAllNodesWithText("Pesquisar", substring = true, useUnmergedTree = true)
                for (i in labels.fetchSemanticsNodes().indices) {
                    labels[i].performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
                        val results = mutableListOf<TextLayoutResult>()
                        assertTrue(action(results))
                        assertTrue(results.none { it.hasVisualOverflow })
                    }
                }
            }
        }
    }
}
