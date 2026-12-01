package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fcc.agent.PreviewArtifactRecord
import com.example.fcc.model.ThemeMode
import com.example.fcc.proxy.ProxyServerState
import com.example.fcc.ui.FccViewModel
import com.example.fcc.ui.components.ChatSidebarDrawerContent
import com.example.fcc.ui.components.ClaudeModelPickerDialog
import com.example.fcc.ui.components.ConnectInitialTarget
import com.example.fcc.ui.components.PreviewSheetDialog
import com.example.fcc.ui.components.SidebarToggleButton
import com.example.fcc.ui.components.StatusPill
import com.example.fcc.ui.components.StatusTone
import com.example.fcc.ui.components.WebConnectDialog
import com.example.fcc.ui.screens.ChatScreen
import com.example.fcc.ui.screens.MessagingScreen
import com.example.fcc.ui.screens.ModelConfigScreen
import com.example.fcc.ui.screens.ProvidersScreen
import com.example.fcc.ui.screens.ServerScreen
import com.example.fcc.ui.screens.TerminalScreen
import com.example.fcc.ui.screens.formatModelFriendly
import com.example.fcc.voice.VoiceDictationController
import com.example.ui.theme.FccTheme
import com.example.ui.theme.LocalFccColors
import kotlinx.coroutines.launch

private enum class SettingsSection(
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FccAppRoot()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FccAppRoot(viewModel: FccViewModel = viewModel()) {
    val config by viewModel.config.collectAsStateWithLifecycle()
    val serverState by viewModel.serverState.collectAsStateWithLifecycle()
    val shizukuStatus by viewModel.shizukuStatus.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val botState by viewModel.botState.collectAsStateWithLifecycle()
    val terminalSessions by viewModel.terminalSessions.collectAsStateWithLifecycle()
    val activeTerminalId by viewModel.activeTerminalSessionId.collectAsStateWithLifecycle()
    val checkResults by viewModel.providerCheckResults.collectAsStateWithLifecycle()
    val testingProviderId by viewModel.testingProviderId.collectAsStateWithLifecycle()
    val refreshingAll by viewModel.refreshingAllModels.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val pendingAttachment by viewModel.pendingAttachment.collectAsStateWithLifecycle()
    val isPreparingImage by viewModel.isPreparingImage.collectAsStateWithLifecycle()
    val isChatStreaming by viewModel.isChatStreaming.collectAsStateWithLifecycle()
    val webAuthState by viewModel.webAuthState.collectAsStateWithLifecycle()
    val openAiPkceSession by viewModel.openAiPkceSession.collectAsStateWithLifecycle()
    val openAiDeviceSession by viewModel.openAiDeviceSession.collectAsStateWithLifecycle()

    val darkTheme = when (config.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    var pendingVoiceInitialDraft by remember { mutableStateOf("") }
    val voiceController = remember(context) { VoiceDictationController(context) }
    val voiceState by voiceController.state.collectAsStateWithLifecycle()

    DisposableEffect(voiceController) {
        onDispose { voiceController.destroy() }
    }

    val snackbarHostState = remember { SnackbarHostState() }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { },
    )
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                voiceController.startListening(pendingVoiceInitialDraft)
            } else {
                scope.launch {
                    snackbarHostState.showSnackbar("Permissão de microfone necessária para falar.")
                }
            }
        },
    )

    var showQuickModelPicker by remember { mutableStateOf(false) }
    var connectDialogTarget by remember { mutableStateOf<ConnectInitialTarget?>(null) }
    var activePreviewArtifact by remember { mutableStateOf<PreviewArtifactRecord?>(null) }
    var showSettingsOverlay by rememberSaveable { mutableStateOf(false) }
    var activeSettingsSection by rememberSaveable { mutableStateOf(SettingsSection.PROVIDERS) }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        viewModel.refreshShizuku()
    }

    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }
    LaunchedEffect(voiceState.errorMessage) {
        voiceState.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            voiceController.clearError()
        }
    }

    FccTheme(darkTheme = darkTheme) {
        val colors = LocalFccColors.current
        val isServerRunning = serverState is ProxyServerState.Running

        val chatGptConnected = config.openaiAccessToken.isNotBlank()
        val geminiConnected = config.apiKeysFor("gemini").isNotEmpty()
        val (accountLabel, accountTone) = when {
            config.model.startsWith("openai/") && chatGptConnected -> "ChatGPT" to StatusTone.SUCCESS
            config.model.startsWith("gemini/") && geminiConnected -> "Gemini" to StatusTone.INFO
            chatGptConnected -> "ChatGPT" to StatusTone.SUCCESS
            geminiConnected -> "Gemini" to StatusTone.INFO
            else -> "Conectar" to StatusTone.WARN
        }

        val sidebarStatusSubtitle = when {
            isServerRunning && (chatGptConnected || geminiConnected) ->
                "$accountLabel • Proxy :${config.port}"
            isServerRunning -> "Proxy ativo (:${config.port})"
            chatGptConnected || geminiConnected -> "$accountLabel conectado"
            else -> "Provedores, modelos e servidor"
        }

        BackHandler(enabled = drawerState.isOpen) {
            scope.launch { drawerState.close() }
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = !showSettingsOverlay,
            drawerContent = {
                ChatSidebarDrawerContent(
                    conversations = conversations,
                    activeConversationId = activeConversationId,
                    statusSubtitle = sidebarStatusSubtitle,
                    onNewChat = {
                        viewModel.startNewChat()
                        scope.launch { drawerState.close() }
                    },
                    onSelectConversation = { id ->
                        viewModel.selectConversation(id)
                        scope.launch { drawerState.close() }
                    },
                    onDeleteConversation = viewModel::deleteConversation,
                    onOpenSettings = {
                        scope.launch {
                            drawerState.close()
                            showSettingsOverlay = true
                        }
                    },
                )
            },
        ) {
            Scaffold(
                contentWindowInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout),
                containerColor = colors.bg,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    CenterAlignedTopAppBar(
                        navigationIcon = {
                            Box(modifier = Modifier.padding(start = 10.dp)) {
                                SidebarToggleButton(
                                    isDrawerOpen = drawerState.isOpen,
                                    onClick = {
                                        keyboardController?.hide()
                                        scope.launch {
                                            if (drawerState.isOpen) drawerState.close()
                                            else drawerState.open()
                                        }
                                    },
                                )
                            }
                        },
                        title = {
                            Surface(
                                shape = CircleShape,
                                color = colors.panelStrong.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, colors.line),
                                modifier = Modifier
                                    .clickable { showQuickModelPicker = true }
                                    .testTag("topbar_model_picker"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = formatModelFriendly(config.model),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.textStrong,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Selecionar modelo",
                                        tint = colors.muted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        },
                        actions = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(end = 10.dp),
                            ) {
                                if (chatMessages.isNotEmpty()) {
                                    Surface(
                                        shape = CircleShape,
                                        color = colors.panelStrong.copy(alpha = 0.72f),
                                        border = BorderStroke(1.dp, colors.line),
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clickable { viewModel.startNewChat() }
                                            .testTag("topbar_new_chat_button"),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Nova conversa",
                                                tint = colors.textStrong,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                                StatusPill(
                                    label = accountLabel,
                                    tone = accountTone,
                                    modifier = Modifier
                                        .clickable { connectDialogTarget = ConnectInitialTarget.CHOOSE }
                                        .testTag("topbar_connect_button"),
                                )
                            }
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = colors.bg,
                        ),
                    )
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    ChatScreen(
                        config = config,
                        messages = chatMessages,
                        pendingAttachment = pendingAttachment,
                        isPreparingImage = isPreparingImage,
                        isStreaming = isChatStreaming,
                        onAttachImageUri = viewModel::attachImageFromUri,
                        onRemovePendingImage = viewModel::removePendingImage,
                        onSendMessage = { prompt ->
                            voiceController.pauseForManualEdit("")
                            viewModel.sendChatMessage(prompt)
                        },
                        onStopStreaming = viewModel::stopChatGeneration,
                        onOpenConnect = { target -> connectDialogTarget = target },
                        onOpenModelPicker = { showQuickModelPicker = true },
                        onOpenAdvancedProviders = {
                            activeSettingsSection = SettingsSection.PROVIDERS
                            showSettingsOverlay = true
                        },
                        onOpenPreview = { artifact -> activePreviewArtifact = artifact },
                        externalVoiceText = voiceState.liveText,
                        isVoiceListening = voiceState.isListening,
                        voiceLevel = voiceState.voiceLevel,
                        onToggleVoice = { currentDraft ->
                            if (voiceState.isListening) {
                                voiceController.stopListening()
                            } else {
                                val micGranted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO,
                                ) == PackageManager.PERMISSION_GRANTED
                                if (micGranted) {
                                    voiceController.startListening(currentDraft)
                                } else {
                                    pendingVoiceInitialDraft = currentDraft
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        onManualDraftEditDuringVoice = { edited ->
                            voiceController.pauseForManualEdit(edited)
                        },
                    )
                }
            }

            // Fullscreen Settings Overlay — opened from the Sidebar footer
            AnimatedVisibility(
                visible = showSettingsOverlay,
                enter = fadeIn() + slideInVertically { it / 12 },
                exit = fadeOut() + slideOutVertically { it / 12 },
            ) {
                BackHandler(enabled = showSettingsOverlay) {
                    showSettingsOverlay = false
                }
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding()
                        .testTag("settings_overlay"),
                    color = colors.bg,
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Surface(
                            color = colors.panel,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { showSettingsOverlay = false },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("close_settings_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = "Voltar ao Chat",
                                            )
                                        }
                                        Text(
                                            text = "Configurações",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.textStrong,
                                        )
                                    }
                                    StatusPill(
                                        label = if (isServerRunning) "Proxy :${config.port}" else "Offline",
                                        tone = if (isServerRunning) StatusTone.SUCCESS else StatusTone.NEUTRAL,
                                        modifier = Modifier
                                            .clickable {
                                                if (isServerRunning) viewModel.stopServer()
                                                else viewModel.startServer()
                                            }
                                            .padding(end = 8.dp)
                                            .testTag("settings_server_pill"),
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    SettingsSection.entries.forEach { section ->
                                        val selected = activeSettingsSection == section
                                        FilterChip(
                                            selected = selected,
                                            onClick = { activeSettingsSection = section },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = section.icon,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            },
                                            label = { Text(stringResource(section.labelRes)) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = colors.accentMuted,
                                                selectedLabelColor = colors.accent,
                                                selectedLeadingIconColor = colors.accent,
                                            ),
                                            modifier = Modifier.testTag(section.testTag),
                                        )
                                    }
                                }
                                HorizontalDivider(color = colors.line)
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (activeSettingsSection) {
                                SettingsSection.PROVIDERS -> ProvidersScreen(
                                    config = config,
                                    checkResults = checkResults,
                                    testingProviderId = testingProviderId,
                                    refreshingAll = refreshingAll,
                                    onRefreshAllModels = viewModel::refreshAllModels,
                                    onTestProvider = viewModel::testProvider,
                                    onSaveProvider = viewModel::updateProviderCredentials,
                                    onSaveCustomProvider = viewModel::upsertCustomProvider,
                                    onDeleteCustomProvider = viewModel::deleteCustomProvider,
                                    onSaveRuntime = viewModel::updateRuntimeSettings,
                                )

                                SettingsSection.MODELS -> ModelConfigScreen(
                                    config = config,
                                    onQuickSwitchModel = viewModel::quickSelectModelAndEffort,
                                    onApplyModelConfig = viewModel::updateModelRouting,
                                )

                                SettingsSection.MESSAGING -> MessagingScreen(
                                    config = config,
                                    botState = botState,
                                    onSaveMessaging = viewModel::updateMessagingConfig,
                                    onStartBot = viewModel::startMessagingBot,
                                    onStopBot = viewModel::stopMessagingBot,
                                )

                                SettingsSection.SERVER -> ServerScreen(
                                    config = config,
                                    serverState = serverState,
                                    shizukuStatus = shizukuStatus,
                                    logs = logs,
                                    onStartServer = viewModel::startServer,
                                    onStopServer = viewModel::stopServer,
                                    onRestartServer = viewModel::restartServer,
                                    onRefreshShizuku = viewModel::refreshShizuku,
                                    onRequestShizukuPermission = viewModel::requestShizukuPermission,
                                    onOpenShizukuApp = { viewModel.openShizukuApp() },
                                    onClearLogs = viewModel::clearLogs,
                                    onThemeChange = viewModel::setThemeMode,
                                )

                                SettingsSection.TERMINAL -> TerminalScreen(
                                    sessions = terminalSessions,
                                    activeSessionId = activeTerminalId,
                                    onSelectSession = viewModel::selectTerminalSession,
                                    onNewSession = viewModel::newTerminalSession,
                                    onCloseSession = viewModel::closeTerminalSession,
                                    onClearSession = viewModel::clearTerminal,
                                    onSubmitCommand = viewModel::submitTerminalCommand,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showQuickModelPicker) {
            ClaudeModelPickerDialog(
                config = config,
                onDismiss = { showQuickModelPicker = false },
                onSelect = viewModel::quickSelectModelAndEffort,
            )
        }

        connectDialogTarget?.let { target ->
            WebConnectDialog(
                initialTarget = target,
                config = config,
                webAuthState = webAuthState,
                openAiPkceSession = openAiPkceSession,
                openAiDeviceSession = openAiDeviceSession,
                onStartOpenAiWebLogin = viewModel::startOpenAiWebLogin,
                onHandleOpenAiCallback = viewModel::handleOpenAiCallbackUrl,
                onRequestOpenAiDeviceCode = viewModel::requestOpenAiDeviceCode,
                onDisconnectOpenAi = viewModel::disconnectOpenAi,
                onConnectGeminiKey = viewModel::connectGeminiWithKey,
                onOpenAdvancedProviders = {
                    activeSettingsSection = SettingsSection.PROVIDERS
                    showSettingsOverlay = true
                },
                onDismiss = {
                    viewModel.resetWebAuth()
                    connectDialogTarget = null
                },
            )
        }

        activePreviewArtifact?.let { artifact ->
            PreviewSheetDialog(
                artifact = artifact,
                onDismiss = { activePreviewArtifact = null },
                onActionMessage = { msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                },
            )
        }
    }
}
