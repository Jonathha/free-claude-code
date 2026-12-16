package com.example

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

}
