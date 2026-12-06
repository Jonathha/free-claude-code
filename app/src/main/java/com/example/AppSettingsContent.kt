package com.example

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.fcc.model.FccConfig
import com.example.fcc.model.ThemeMode
import com.example.fcc.ui.FccViewModel
import com.example.fcc.ui.screens.SecretVaultScreen
import com.example.ui.theme.LocalFccColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun AppSettingsContent(viewModel: FccViewModel, config: FccConfig, ui: AppUiState) {
    val dark = LocalFccColors.current.isDark
    val context = LocalContext.current
    AnimatedContent(
        targetState = ui.settingsPage,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            val direction = if (targetState == AppSettingsPage.HOME) -1 else 1
            (fadeIn(tween(200)) + slideInHorizontally(tween(200)) { direction * it / 14 })
                .togetherWith(fadeOut(tween(160)) + slideOutHorizontally(tween(160)) { -direction * it / 14 })
        },
        label = "app_settings_page",
    ) { page ->
        val onBack = { if (ui.showSettings && ui.settingsPage == page) ui.closeSettingsPage() }
        when (page) {
            AppSettingsPage.HOME, AppSettingsPage.VOICE -> Box(
                Modifier.fillMaxSize().testTag(if (page == AppSettingsPage.HOME) "app_settings_home" else "app_settings_voice"),
            ) {
                SettingsLocalHtml(
                    voice = page == AppSettingsPage.VOICE,
                    dark = dark,
                    themeMode = config.themeMode.name,
                    initialScroll = { if (page == AppSettingsPage.HOME) ui.settingsScrollY else 0 },
                    onScroll = { if (page == AppSettingsPage.HOME) ui.settingsScrollY = it },
                    onAction = action@{ action ->
                        if (!ui.showSettings || ui.settingsPage != page || !action.isAvailableOn(page)) return@action
                        when (action) {
                            AppSettingsAction.CLOSE -> ui.closeSettingsPage()
                            AppSettingsAction.PERSONALIZATION -> ui.openSettingsPage(AppSettingsPage.PERSONALIZATION)
                            AppSettingsAction.VOICE -> ui.openSettingsPage(AppSettingsPage.VOICE)
                            AppSettingsAction.VAULT -> ui.openSettingsPage(AppSettingsPage.VAULT)
                            AppSettingsAction.MEMORY -> ui.openSettingsPage(AppSettingsPage.MEMORY)
                            AppSettingsAction.TECHNICAL -> ui.openSettingsPage(AppSettingsPage.TECHNICAL)
                            AppSettingsAction.THEME_LIGHT -> viewModel.setThemeMode(ThemeMode.LIGHT)
                            AppSettingsAction.THEME_DARK -> viewModel.setThemeMode(ThemeMode.DARK)
                            AppSettingsAction.THEME_SYSTEM -> viewModel.setThemeMode(ThemeMode.SYSTEM)
                            AppSettingsAction.MICROPHONE_PERMISSION -> {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                    .setData(Uri.fromParts("package", context.packageName, null))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { context.startActivity(intent) }.onFailure {
                                    Toast.makeText(context, "Não foi possível abrir as permissões.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                )
            }
            AppSettingsPage.PERSONALIZATION -> SettingsPersonalizationPage(
                customization = config.agentCustomization,
                onBack = onBack,
                onSave = { value ->
                    withContext(Dispatchers.IO) { viewModel.saveAgentCustomization(value) }
                },
            )
            AppSettingsPage.VAULT -> SecretVaultScreen(
                viewModel = viewModel,
                modifier = Modifier.fillMaxSize().testTag("settings_vault"),
            ) { onAdd ->
                SettingsNativeHeader(title = "Cofre de credenciais", onBack = onBack, onAdd = onAdd)
            }
            AppSettingsPage.MEMORY -> SettingsMemoryPage(
                store = viewModel.runtime.projectMemory,
                conversations = viewModel.conversations,
                dark = dark,
                isActive = { ui.showSettings && ui.settingsPage == page },
                onBack = onBack,
            )
            AppSettingsPage.TECHNICAL, AppSettingsPage.TECHNICAL_DIRECT ->
                Column(Modifier.fillMaxSize().testTag("technical_panel")) {
                    SettingsOverlayHeader(viewModel = viewModel, config = config, ui = ui)
                    SettingsSectionContent(viewModel = viewModel, config = config, ui = ui)
                }
        }
    }
}
