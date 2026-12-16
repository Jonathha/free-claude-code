package com.example

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fcc.FccRuntime
import com.example.fcc.diagnostics.DiagnosticLog
import com.example.fcc.model.ThemeMode
import com.example.ui.theme.FccTheme
import io.github.eslamasabry.opencode_mobile.OcApplication
import io.github.eslamasabry.oc.feature.settings.ui.HostSetting
import io.github.eslamasabry.oc.feature.settings.ui.HostSettings
import io.github.eslamasabry.oc.feature.chats.ui.ApplicationHistory
import io.github.eslamasabry.oc.feature.chats.ui.ApplicationConversation
import com.example.fcc.ui.FccViewModel
import com.example.fcc.ui.components.SidebarConversationDialog

internal class OpenCodeHost : OcApplication(), OpenCodeEntry, io.github.eslamasabry.opencode_mobile.LocalExecutionHost {
    override suspend fun firstLaunch(): Boolean = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val prefs = getSharedPreferences("fcc.opencode.entry", MODE_PRIVATE)
        if (prefs.getBoolean("presented", false)) return@withContext false
        val linux = io.github.eslamasabry.opencode_mobile.BuiltinLinux.get(this@OpenCodeHost)
        if (linux.installed) return@withContext false
        try {
            linux.checkDeviceSupport()
            true
        } catch (failure: Exception) {
            DiagnosticLog.record("WARN", "OpenCode", "Local boundary unavailable: " + failure.javaClass.simpleName)
            false
        }
    }

    override fun requireProtectedServices() {
        val config = FccRuntime.get(this).configStore.ensureLocalProxyAuth()
        check(com.example.fcc.proxy.AdminAccess.protectedProxy(config)) {
            "Ative a autenticação do proxy e defina um token privado de pelo menos 24 caracteres nas configurações do servidor FCC."
        }
        com.example.fcc.proxy.AdminAccess.localExecutionStarted = true
    }

    override fun onCreate() {
        super.onCreate()
        if (isMainProcess()) {
            DiagnosticLog.install(this)
            if (java.io.File(filesDir, "linux/ubuntu.ready").isFile) {
                com.example.fcc.proxy.AdminAccess.localExecutionStarted = true
            }
        }
    }

    override fun onDiagnostic(level: String, source: String) {
        DiagnosticLog.record(level, "OpenCode", source)
    }

    override val fccReportBridge: io.github.eslamasabry.opencode_mobile.FccReportBridge =
        object : io.github.eslamasabry.opencode_mobile.FccReportBridge {
            override val canSend: Boolean
                get() = !BuildConfig.DEBUG && BuildConfig.FCC_UPDATE_BASE_URL.isNotBlank()

            override fun fccDiagnosticLines(): List<String> =
                DiagnosticLog.snapshot().asReversed()

            override suspend fun send(
                submission: io.github.eslamasabry.opencode_mobile.FccReportSubmission,
            ): io.github.eslamasabry.opencode_mobile.FccReportOutcome =
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    if (!canSend) return@withContext io.github.eslamasabry.opencode_mobile.FccReportOutcome.Unavailable
                    val payload = com.example.fcc.integrity.ProblemReportPayload(
                        manufacturer = android.os.Build.MANUFACTURER.orEmpty().ifBlank { "unknown" },
                        model = android.os.Build.MODEL.orEmpty().ifBlank { "unknown" },
                        androidVersion = android.os.Build.VERSION.RELEASE.orEmpty()
                            .ifBlank { android.os.Build.SDK_INT.toString() },
                        androidSdk = android.os.Build.VERSION.SDK_INT,
                        appVersion = BuildConfig.VERSION_NAME.ifBlank { BuildConfig.VERSION_CODE.toString() },
                        message = submission.message,
                        errorLogs = submission.errorLogs,
                        screenLogs = submission.screenLogs,
                        requestId = submission.requestId,
                    )
                    when (
                        val result = com.example.fcc.integrity.ReleasePresence.sendProblemReport(
                            applicationContext,
                            BuildConfig.FCC_UPDATE_BASE_URL,
                            BuildConfig.VERSION_CODE,
                            payload,
                        )
                    ) {
                        is com.example.fcc.integrity.ProblemReportResult.Accepted ->
                            io.github.eslamasabry.opencode_mobile.FccReportOutcome.Accepted(
                                result.reportId,
                                result.duplicate,
                            )
                        is com.example.fcc.integrity.ProblemReportResult.DailyLimitReached ->
                            io.github.eslamasabry.opencode_mobile.FccReportOutcome.DailyLimitReached(result.message)
                        is com.example.fcc.integrity.ProblemReportResult.Rejected ->
                            io.github.eslamasabry.opencode_mobile.FccReportOutcome.Rejected(result.code, result.message)
                        com.example.fcc.integrity.ProblemReportResult.Unavailable ->
                            io.github.eslamasabry.opencode_mobile.FccReportOutcome.Unavailable
                    }
                }
        }

    override fun destination(context: Context) =
        Intent(context, io.github.eslamasabry.opencode_mobile.MainActivity::class.java)

    private var historyOwner by mutableStateOf<FccViewModel?>(null)

    override fun bindHistory(owner: FccViewModel): () -> Unit {
        historyOwner = owner
        return { if (historyOwner === owner) historyOwner = null }
    }

    override val settingsContent: @Composable () -> HostSettings? = {
        val owner = historyOwner
        if (owner == null) null else {
            val config by owner.config.collectAsStateWithLifecycle()
            val ui = rememberAppUiState(owner)
            ui.embeddedSettings = true
            val rows = buildList {
                fun page(title: String, page: AppSettingsPage) {
                    add(HostSetting(page.name, title) { ui.openSettingsPage(page) })
                }
                add(HostSetting(
                    SettingsSection.PROVIDERS.name,
                    "Provedores e chaves de API",
                    showOnHub = true,
                    open = ui::openProviderPanel,
                ))
                page("Personalização", AppSettingsPage.PERSONALIZATION)
                page("Voz e ditado", AppSettingsPage.VOICE)
                page("Cofre de credenciais", AppSettingsPage.VAULT)
                page("Memória", AppSettingsPage.MEMORY)
                for ((name, mode) in listOf("Claro" to ThemeMode.LIGHT, "Escuro" to ThemeMode.DARK, "Sistema" to ThemeMode.SYSTEM)) {
                    add(HostSetting(mode.name, "Tema do FCC • $name", true, mode == config.themeMode) {
                        owner.setThemeMode(mode)
                    })
                }
                page("Painel técnico", AppSettingsPage.TECHNICAL)
                for (section in SettingsSection.entries) {
                    if (section == SettingsSection.PROVIDERS) continue
                    add(HostSetting(section.name, getString(section.labelRes)) {
                        ui.settingsSection = section
                        ui.openSettingsPage(AppSettingsPage.TECHNICAL_DIRECT)
                    })
                }
            }
            HostSettings(rows) {
                if (ui.showSettings) {
                    val dark = when (config.themeMode) {
                        ThemeMode.LIGHT -> false
                        ThemeMode.DARK -> true
                        ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
                    }
                    FccTheme(darkTheme = dark) {
                        SettingsOverlay(owner, config, ui)
                        AppDialogs(owner, config, ui)
                    }
                }
            }
        }
    }

    override val historyContent: @Composable () -> ApplicationHistory? = {
        val owner = historyOwner
        val activity = androidx.activity.compose.LocalActivity.current
        if (owner == null || activity == null) null else {
            val conversations by owner.conversations.collectAsStateWithLifecycle()
            var dialog by remember(owner) { mutableStateOf<Pair<String, Boolean>?>(null) }
            val selected = conversations.firstOrNull { it.id == dialog?.first }
            if (selected != null) FccTheme {
                SidebarConversationDialog(
                    conversation = selected,
                    rename = dialog?.second == true,
                    onDismiss = { dialog = null },
                    onRename = { owner.renameConversation(selected.id, it); dialog = null },
                    onDelete = { owner.deleteConversation(selected.id); dialog = null },
                )
            }
            remember(owner, activity, conversations) {
                ApplicationHistory(conversations.sortedByDescending { it.isPinned }.map { row ->
                    ApplicationConversation(
                        row.id, row.title, row.updatedAtMs, row.isPinned,
                        open = { owner.selectConversation(row.id); activity.finish() },
                        pin = { owner.toggleConversationPin(row.id) },
                        rename = { dialog = row.id to true },
                        delete = { dialog = row.id to false },
                    )
                }) { owner.startNewChat(); activity.finish() }
            }
        }
    }

    override fun onModelSelected(owner: String, profile: String, session: String) {
        if (owner != historyOwner?.activeConversationId?.value) return
        getSharedPreferences("fcc.opencode.links", MODE_PRIVATE).edit()
            .putString("profile.$owner", profile)
            .putString("session.$owner", session)
            .apply()
    }
}
