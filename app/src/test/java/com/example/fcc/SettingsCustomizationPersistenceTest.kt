package com.example.fcc

import com.example.fcc.model.FccConfig
import com.example.fcc.model.ThemeMode
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsCustomizationPersistenceTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun existingConfigurationOpensWithBlankCustomization() {
        val config = json.decodeFromString<FccConfig>("""{"themeMode":"LIGHT","port":9130}""")
        assertEquals("", config.agentCustomization)
        assertEquals(ThemeMode.LIGHT, config.themeMode)
        assertEquals(9130, config.port)
    }

    @Test
    fun customizationRoundTripDoesNotChangeOtherSettings() {
        val old = FccConfig(themeMode = ThemeMode.SYSTEM, port = 9180)
        val changed = old.copy(agentCustomization = "Responda em português.\nUse exemplos curtos.")
        val reopened = json.decodeFromString<FccConfig>(json.encodeToString(FccConfig.serializer(), changed))
        assertEquals(changed.agentCustomization, reopened.agentCustomization)
        assertEquals(old, reopened.copy(agentCustomization = ""))
    }
}
