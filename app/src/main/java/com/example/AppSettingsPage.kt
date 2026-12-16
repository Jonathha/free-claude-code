package com.example

internal enum class AppSettingsPage {
    HOME, PERSONALIZATION, VOICE, VAULT, MEMORY, TECHNICAL, TECHNICAL_DIRECT;

    val parent: AppSettingsPage?
        get() = if (this == HOME || this == TECHNICAL_DIRECT) null else HOME
}
