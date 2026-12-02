package com.example

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.ui.graphics.vector.ImageVector

internal enum class SettingsSection(
    val labelRes: Int,
    val icon: ImageVector,
    val testTag: String,
) {
    PROVIDERS(R.string.nav_providers, Icons.Default.Cloud, "tab_providers"),
    MODELS(R.string.nav_models, Icons.Default.Tune, "tab_models"),
    MESSAGING(R.string.nav_messaging, Icons.Default.Forum, "tab_messaging"),
    SERVER(R.string.nav_server, Icons.Default.Dns, "tab_server"),
    TERMINAL(R.string.nav_terminal, Icons.Default.Terminal, "tab_terminal"),
}
