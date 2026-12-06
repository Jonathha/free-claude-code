package com.example

internal enum class AppSettingsPage {
    HOME, PERSONALIZATION, VOICE, VAULT, MEMORY, TECHNICAL, TECHNICAL_DIRECT;

    val parent: AppSettingsPage?
        get() = if (this == HOME || this == TECHNICAL_DIRECT) null else HOME
}

internal enum class AppSettingsAction(val path: String) {
    CLOSE("close"),
    PERSONALIZATION("personalization"),
    VOICE("voice"),
    VAULT("vault"),
    MEMORY("memory"),
    TECHNICAL("technical"),
    THEME_LIGHT("theme-light"),
    THEME_DARK("theme-dark"),
    THEME_SYSTEM("theme-system"),
    MICROPHONE_PERMISSION("microphone-permission");

    fun isAvailableOn(page: AppSettingsPage): Boolean = when (page) {
        AppSettingsPage.HOME -> this != MICROPHONE_PERMISSION
        AppSettingsPage.VOICE -> this == CLOSE || this == MICROPHONE_PERMISSION
        else -> false
    }

    companion object {
        private const val PREFIX = "fcc-settings://action/"

        fun fromUrl(url: String): AppSettingsAction? = entries.firstOrNull { url == PREFIX + it.path }
    }
}
