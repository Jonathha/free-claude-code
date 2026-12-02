package com.example

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fcc.model.ThemeMode
import com.example.fcc.ui.FccViewModel
import com.example.ui.theme.FccTheme

@Composable
fun FccAppRoot(viewModel: FccViewModel = viewModel()) {
    val config by viewModel.config.collectAsStateWithLifecycle()
    val darkTheme = when (config.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    FccTheme(darkTheme = darkTheme) {
        AppShell(viewModel = viewModel, config = config)
    }
}
