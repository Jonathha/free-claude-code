package com.example

import android.content.Context
import android.content.Intent
import android.util.Base64
import android.webkit.MimeTypeMap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fcc.FccRuntime
import com.example.fcc.agent.AgentPhase
import com.example.fcc.agent.AgentStepIconKind
import com.example.fcc.agent.AgentStepRecord
import com.example.fcc.agent.AgentStepStatus
import com.example.fcc.agent.PreviewArtifactRecord
import com.example.fcc.diagnostics.DiagnosticLog
import com.example.fcc.model.ThemeMode
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.components.PreviewSheetDialog
import com.example.fcc.ui.screens.ChatScreen
import com.example.ui.theme.FccTheme
import io.github.eslamasabry.oc.feature.chat.composer.EmbeddedFile
import io.github.eslamasabry.oc.feature.chat.composer.EmbeddedSession
import io.github.eslamasabry.oc.feature.chat.composer.EmbeddedWork
import io.github.eslamasabry.opencode_mobile.OcApplication
import kotlinx.coroutines.launch
import io.github.eslamasabry.oc.feature.settings.ui.HostSetting
import io.github.eslamasabry.oc.feature.settings.ui.HostSettings
import io.github.eslamasabry.oc.feature.chats.ui.ApplicationHistory
import io.github.eslamasabry.oc.feature.chats.ui.ApplicationConversation
import com.example.fcc.ui.FccViewModel
import com.example.fcc.ui.components.SidebarConversationDialog
import java.io.File
import java.security.MessageDigest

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
        val config = FccRuntime.get(this).configStore.current()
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

    override val conversationContent: @Composable (EmbeddedSession) -> Unit = { session ->
        val store = FccRuntime.get(this).configStore
        val config by store.config.collectAsStateWithLifecycle()
        val dark = when (config.themeMode) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
        }
        FccTheme(darkTheme = dark) {
            val activity = androidx.activity.compose.LocalActivity.current
            val scope = rememberCoroutineScope()
            val notices = remember { SnackbarHostState() }
            val voice = rememberVoiceBinding(scope, notices)
            var models by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
            // [MainActivity] restores the linked conversation first; the launch request is then consumed
            // here, once, by the first conversation the person sees. Keeping it in the launch Intent means
            // it never leaks into a later OpenCode launch if this one ends before a chat opens.
            LaunchedEffect(activity) {
                val intent = activity?.intent
                if (intent != null && intent.getBooleanExtra("fcc.models", false)) {
                    intent.removeExtra("fcc.models")
                    models = true
                }
            }
            var preview by remember { mutableStateOf<PreviewArtifactRecord?>(null) }
            val key = "oc:${session.profile.length}:${session.profile}:${session.session}"
            val imageCache = remember(session.profile, session.session) {
                mutableMapOf<String, Pair<String, String>>()
            }
            val messages = remember(session.messages, session.busy) {
                session.messages.mapIndexed { index, row ->
                    val role = if (row.user) "user" else "assistant"
                    val imageFile = if (row.user) {
                        row.files.firstOrNull { it.isImage && !it.url.isNullOrBlank() }
                    } else {
                        null
                    }
                    val image = imageFile?.let { file ->
                        val cached = imageCache.getOrPut(file.url!!) {
                            materializePromptImage(file) ?: ("" to "")
                        }
                        cached.takeIf { it.first.isNotEmpty() }
                    }
                    val remainingFiles = row.files.filterNot { image != null && it === imageFile }
                    val text = buildString {
                        append(row.text)
                        if (remainingFiles.isNotEmpty()) {
                            if (isNotEmpty()) append("\n\n")
                            append("Anexos: ")
                            append(remainingFiles.joinToString(", ") { it.name })
                        }
                    }
                    ChatUiMessage(
                        id = "$key:${row.id}", role = role, text = text,
                        thinking = row.thinking, isError = row.failed,
                        modelLabel = row.model.orEmpty(),
                        imagePath = image?.first,
                        imageMimeType = image?.second,
                        isStreaming = !row.user && session.busy && index == session.messages.lastIndex,
                        agentSteps = row.work.toAgentSteps("$key:${row.id}"),
                        activePhase = when {
                            row.failed -> AgentPhase.FAILED
                            row.stopped -> AgentPhase.CANCELLED
                            row.work?.state == "Running" -> AgentPhase.EXECUTING_TOOLS
                            row.work != null -> AgentPhase.COMPLETED
                            else -> AgentPhase.IDLE
                        },
                        activePhaseLabel = if (row.work?.state == "Running") "OpenCode em execução" else "",
                        streamErrorDetail = row.failureReason.takeIf { row.failed },
                    )
                }
            }
            fun submit(text: String) {
                scope.launch {
                    if (!session.send(text)) notices.showSnackbar("O OpenCode não aceitou a mensagem.")
                }
            }
            Box(Modifier.fillMaxSize()) {
                ChatScreen(
                    config = config, messages = messages, conversationId = key,
                    pendingAttachment = null, isPreparingImage = false, isStreaming = session.busy,
                    onAttachImageUri = { session.attach() }, onRemovePendingImage = { if (session.attachments.isNotEmpty()) session.remove(session.attachments.lastIndex) },
                    externalFiles = session.attachments, removeExternalFile = session.remove,
                    externalDraft = session.draft, externalDraftChanged = session.draftChanged,
                    externalSend = { text ->
                        val accepted = session.send(text)
                        if (!accepted) scope.launch { notices.showSnackbar("O OpenCode não aceitou a mensagem.") }
                        accepted
                    },
                    externalAttachmentPicker = session.attach,
                    externalModelLabel = session.modelLabel ?: "OpenCode",
                    onSendMessage = ::submit, onStopStreaming = session.stop,
                    onBeforeSend = { session.canSend },
                    onOpenConnect = { models = true }, onOpenAdvancedProviders = { models = true },
                    onOpenModelPicker = { models = true }, onOpenPreview = { preview = it },
                    externalVoiceText = voice.liveText, isVoiceListening = voice.isListening,
                    voiceLevel = voice.voiceLevel, onToggleVoice = voice.onToggle,
                    onManualDraftEditDuringVoice = voice.onManualEdit,
                )
                SnackbarHost(notices, Modifier.align(Alignment.TopCenter))
            }
            session.picker(models, { models = false }) {
                val owner = activity?.intent?.getStringExtra("fcc.owner")
                if (owner != null && owner == historyOwner?.activeConversationId?.value) {
                    getSharedPreferences("fcc.opencode.links", MODE_PRIVATE).edit()
                        .putString("profile.$owner", session.profile)
                        .putString("session.$owner", session.session)
                        .apply()
                }
            }
            preview?.let { PreviewSheetDialog(it, { preview = null }, ::submit) }
        }
    }

    /** Writes the first data-URL prompt picture to the app cache so FCC's bubble can show it. */
    private fun materializePromptImage(file: EmbeddedFile): Pair<String, String>? {
        val mime = file.mime ?: return null
        if (!mime.startsWith("image/")) return null
        val url = file.url ?: return null
        if (!url.startsWith("data:", ignoreCase = true)) return null
        val comma = url.indexOf(',')
        if (comma <= 5) return null
        val metadata = url.substring(5, comma)
        val payload = url.substring(comma + 1)
        val bytes = runCatching {
            if (metadata.contains(";base64", ignoreCase = true)) {
                Base64.decode(payload, Base64.DEFAULT)
            } else {
                java.net.URLDecoder.decode(payload, Charsets.UTF_8.name()).toByteArray(Charsets.UTF_8)
            }
        }.getOrNull() ?: return null
        if (bytes.isEmpty()) return null
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "img"
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
        val directory = File(cacheDir, "opencode/prompt-images").apply { mkdirs() }
        val target = File(directory, "$digest.$extension")
        if (!target.isFile || target.length() != bytes.size.toLong()) {
            runCatching { target.writeBytes(bytes) }.getOrNull() ?: return null
        }
        return target.absolutePath to mime
    }

    private fun EmbeddedWork?.toAgentSteps(id: String): List<AgentStepRecord> =
        this?.let { work ->
            listOf(
                AgentStepRecord(
                    id = "$id:work",
                    title = when (work.state) {
                        "Running" -> "OpenCode trabalhando"
                        "EndedFailed" -> "OpenCode concluiu com falhas"
                        "Stopped" -> "OpenCode interrompido"
                        else -> "OpenCode concluiu"
                    },
                    detail = buildString {
                        append(work.calls)
                        append(if (work.calls == 1) " chamada" else " chamadas")
                        if (work.failed > 0) {
                            append(" • ")
                            append(work.failed)
                            append(if (work.failed == 1) " falha" else " falhas")
                        }
                    },
                    toolName = "opencode",
                    status = when (work.state) {
                        "Running" -> AgentStepStatus.RUNNING
                        "EndedFailed" -> AgentStepStatus.ERROR
                        else -> AgentStepStatus.DONE
                    },
                    iconKind = AgentStepIconKind.TERMINAL,
                    timestampMs = 0L,
                )
            )
        }.orEmpty()
}
