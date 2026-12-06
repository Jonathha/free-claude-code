package com.example

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsRouteTest {
    @Test
    fun settingsSubpagesReturnHomeButDirectTechnicalEntryReturnsToChat() {
        val home = AppSettingsPage.HOME
        assertNull(home.parent)
        assertNull(AppSettingsPage.TECHNICAL_DIRECT.parent)
        assertEquals(home, AppSettingsPage.TECHNICAL.parent)
        assertEquals(home, AppSettingsPage.PERSONALIZATION.parent)
        assertEquals(home, AppSettingsPage.VOICE.parent)
        assertEquals(home, AppSettingsPage.VAULT.parent)
        assertEquals(home, AppSettingsPage.MEMORY.parent)
    }

    @Test
    fun htmlAcceptsOnlyExactLocalActionsAndRestrictsThemToTheRightPage() {
        assertEquals(AppSettingsAction.TECHNICAL, AppSettingsAction.fromUrl("fcc-settings://action/technical"))
        assertNull(AppSettingsAction.fromUrl("https://action/technical"))
        assertNull(AppSettingsAction.fromUrl("fcc-settings://action/technical?extra=1"))
        assertNull(AppSettingsAction.fromUrl("fcc-settings://action/%74echnical"))
        assertNull(AppSettingsAction.fromUrl("fcc-settings://action/technical/"))
        assertNull(AppSettingsAction.fromUrl("fcc-settings://action/unknown"))
        assertNull(AppSettingsAction.fromUrl("fcc-settings://action@bad.example/technical"))
        assertEquals(AppSettingsAction.MEMORY, AppSettingsAction.fromUrl("fcc-settings://action/memory"))
        assertTrue(AppSettingsAction.MEMORY.isAvailableOn(AppSettingsPage.HOME))
        assertFalse(AppSettingsAction.MEMORY.isAvailableOn(AppSettingsPage.VOICE))
        assertFalse(AppSettingsAction.TECHNICAL.isAvailableOn(AppSettingsPage.VOICE))
        assertTrue(AppSettingsAction.MICROPHONE_PERMISSION.isAvailableOn(AppSettingsPage.VOICE))
        assertFalse(AppSettingsAction.MICROPHONE_PERMISSION.isAvailableOn(AppSettingsPage.HOME))
    }

    @Test
    fun systemThemeChangesColorsWithoutSelectingADifferentOption() {
        val stub = "__THEME_CLASS__|__SYSTEM_SELECTED__|__SYSTEM_PRESSED__|__DARK_SELECTED__|__DARK_PRESSED__"
        assertEquals("dark|is-selected|true||false", settingsHtml(stub, true, "SYSTEM"))
        assertEquals("light|is-selected|true||false", settingsHtml(stub, false, "SYSTEM"))
        assertEquals("dark||false|is-selected|true", settingsHtml(stub, true, "DARK"))
    }
}
