package com.example.fcc.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.fcc.auth.OpenAiDeviceCodeSession
import com.example.fcc.auth.OpenAiPkceSession
import com.example.fcc.auth.WebAccountAuthManager
import com.example.fcc.auth.WebAuthState
import com.example.fcc.model.FccConfig
import com.example.ui.theme.LocalFccColors
import com.example.ui.theme.MonoTextStyle

enum class ConnectInitialTarget {
    CHOOSE,
    CHATGPT,
    GEMINI,
}

private enum class ConnectStep {
    CHOOSE,
    CHATGPT_WEB,
    CHATGPT_DEVICE,
    GEMINI_WEB,
}

@Composable
fun WebConnectDialog(
    initialTarget: ConnectInitialTarget,
    config: FccConfig,
    webAuthState: WebAuthState,
    openAiPkceSession: OpenAiPkceSession?,
    openAiDeviceSession: OpenAiDeviceCodeSession?,
    onStartOpenAiWebLogin: () -> Unit,
    onHandleOpenAiCallback: (String) -> Unit,
    onRequestOpenAiDeviceCode: () -> Unit,
    onDisconnectOpenAi: () -> Unit,
    onConnectGeminiKey: (String) -> Unit,
    onOpenAdvancedProviders: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalFccColors.current
    var step by remember(initialTarget) {
        mutableStateOf(
            when (initialTarget) {
                ConnectInitialTarget.CHATGPT -> ConnectStep.CHATGPT_WEB
                ConnectInitialTarget.GEMINI -> ConnectStep.GEMINI_WEB
                ConnectInitialTarget.CHOOSE -> ConnectStep.CHOOSE
            }
        )
    }

    LaunchedEffect(initialTarget) {
        if (initialTarget == ConnectInitialTarget.CHATGPT && openAiPkceSession == null) {
            onStartOpenAiWebLogin()
        }
    }

    LaunchedEffect(webAuthState) {
        if (webAuthState is WebAuthState.Connected) {
            onDismiss()
        }
    }

    val isFullWeb = step == ConnectStep.CHATGPT_WEB || step == ConnectStep.GEMINI_WEB

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = if (isFullWeb) {
                Modifier
                    .fillMaxSize()
                    .imePadding()
            } else {
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 24.dp)
            },
            shape = if (isFullWeb) RoundedCornerShape(0.dp) else RoundedCornerShape(22.dp),
            color = colors.bg,
            border = if (isFullWeb) null else BorderStroke(1.dp, colors.lineStrong),
        ) {
            when (step) {
                ConnectStep.CHOOSE -> ChooseAccountContent(
                    config = config,
                    onChooseChatGpt = {
                        onStartOpenAiWebLogin()
                        step = ConnectStep.CHATGPT_WEB
                    },
                    onChooseGemini = {
                        step = ConnectStep.GEMINI_WEB
                    },
                    onDisconnectChatGpt = onDisconnectOpenAi,
                    onOpenAdvancedProviders = {
                        onDismiss()
                        onOpenAdvancedProviders()
                    },
                    onClose = onDismiss,
                )

                ConnectStep.CHATGPT_WEB -> ChatGptWebProxyStep(
                    pkceSession = openAiPkceSession,
                    webAuthState = webAuthState,
                    onCallbackIntercepted = onHandleOpenAiCallback,
                    onSwitchToDeviceCode = {
                        onRequestOpenAiDeviceCode()
                        step = ConnectStep.CHATGPT_DEVICE
                    },
                    onBack = { step = ConnectStep.CHOOSE },
                    onClose = onDismiss,
                )

                ConnectStep.CHATGPT_DEVICE -> ChatGptDeviceCodeStep(
                    deviceSession = openAiDeviceSession,
                    webAuthState = webAuthState,
                    onRetry = onRequestOpenAiDeviceCode,
                    onBackToWeb = {
                        onStartOpenAiWebLogin()
                        step = ConnectStep.CHATGPT_WEB
                    },
                    onClose = onDismiss,
                )

                ConnectStep.GEMINI_WEB -> GeminiWebProxyStep(
                    webAuthState = webAuthState,
                    onConnectKey = onConnectGeminiKey,
                    onBack = { step = ConnectStep.CHOOSE },
                    onClose = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun ChooseAccountContent(
    config: FccConfig,
    onChooseChatGpt: () -> Unit,
    onChooseGemini: () -> Unit,
    onDisconnectChatGpt: () -> Unit,
    onOpenAdvancedProviders: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalFccColors.current
    val chatGptConnected = config.openaiAccessToken.isNotBlank()
    val geminiConnected = config.apiKeysFor("gemini").isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Conectar conta",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textStrong,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Entre pelo nosso proxy web para conversar direto aqui.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Fechar", tint = colors.muted)
            }
        }

        // ChatGPT Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onChooseChatGpt)
                .testTag("connect_chatgpt_card"),
            shape = RoundedCornerShape(16.dp),
            color = colors.panel,
            border = BorderStroke(
                1.dp,
                if (chatGptConnected) colors.accent.copy(alpha = 0.6f) else colors.lineStrong,
            ),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(colors.accentMuted),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = null,
                            tint = colors.accent,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ChatGPT (OpenAI)",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textStrong,
                        )
                        Text(
                            text = if (chatGptConnected) {
                                "Conectado${config.openaiEmail.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()}"
                            } else {
                                "Conecte sua conta OpenAI via login web OAuth"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (chatGptConnected) colors.accent else colors.muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (chatGptConnected) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Conectado",
                            tint = colors.accent,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onChooseChatGpt,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("connect_chatgpt_button"),
                    ) {
                        Text(if (chatGptConnected) "Reconectar ChatGPT" else "Entrar no ChatGPT")
                    }
                    if (chatGptConnected) {
                        OutlinedButton(
                            onClick = onDisconnectChatGpt,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Sair")
                        }
                    }
                }
            }
        }

        // Gemini Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onChooseGemini)
                .testTag("connect_gemini_card"),
            shape = RoundedCornerShape(16.dp),
            color = colors.panel,
            border = BorderStroke(
                1.dp,
                if (geminiConnected) colors.info.copy(alpha = 0.6f) else colors.lineStrong,
            ),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(colors.infoBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = colors.info,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Gemini (Google)",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textStrong,
                        )
                        Text(
                            text = if (geminiConnected) {
                                "Conectado • Plano gratuito Google AI Studio"
                            } else {
                                "Entre no Google AI Studio pelo proxy web em 1 toque"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (geminiConnected) colors.info else colors.muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (geminiConnected) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Conectado",
                            tint = colors.info,
                        )
                    }
                }
                Button(
                    onClick = onChooseGemini,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.info),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("connect_gemini_button"),
                ) {
                    Text(if (geminiConnected) "Trocar conta Gemini" else "Entrar no Gemini")
                }
            }
        }

        HorizontalDivider(color = colors.line)

        TextButton(
            onClick = onOpenAdvancedProviders,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Outros 59 provedores / Chaves manuais (Groq, NIM...)")
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun ChatGptWebProxyStep(
    pkceSession: OpenAiPkceSession?,
    webAuthState: WebAuthState,
    onCallbackIntercepted: (String) -> Unit,
    onSwitchToDeviceCode: () -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalFccColors.current
    var pageProgress by remember { mutableStateOf(0) }
    var handledCallback by remember(pkceSession?.state) { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Header
        Surface(color = colors.panel, tonalElevation = 2.dp) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Conectar ChatGPT",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textStrong,
                        )
                        Text(
                            text = when (webAuthState) {
                                is WebAuthState.InProgress -> webAuthState.message
                                is WebAuthState.Failed -> webAuthState.message
                                else -> "Proxy Web OAuth seguro (localhost)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (webAuthState is WebAuthState.Failed) colors.error else colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(onClick = onSwitchToDeviceCode) {
                        Text("Usar código")
                    }
                    IconButton(onClick = onClose) {
                        Icon(Icons.Default.Close, contentDescription = "Fechar")
                    }
                }
                if (pageProgress in 1..99 || webAuthState is WebAuthState.InProgress) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = colors.accent,
                    )
                }
            }
        }

        if (pkceSession == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accent)
            }
        } else {
            var webViewRef by remember { mutableStateOf<WebView?>(null) }
            DisposableEffect(Unit) {
                onDispose {
                    webViewRef?.stopLoading()
                    webViewRef?.destroy()
                }
            }
            AndroidView(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewRef = this
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.userAgentString = settings.userAgentString.replace("; wv", "")
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                pageProgress = newProgress
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            private fun maybeHandle(url: String?): Boolean {
                                if (url.isNullOrBlank()) return false
                                val isLocalCallback = url.startsWith("http://localhost:1455/auth/callback") ||
                                    url.startsWith("http://127.0.0.1:1455/auth/callback") ||
                                    url.startsWith("http://localhost:1457/auth/callback") ||
                                    url.startsWith("http://127.0.0.1:1457/auth/callback")
                                if (isLocalCallback && !handledCallback) {
                                    handledCallback = true
                                    onCallbackIntercepted(url)
                                    return true
                                }
                                return false
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                return maybeHandle(request?.url?.toString())
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                maybeHandle(url)
                            }
                        }
                        loadUrl(pkceSession.authUrl)
                    }
                },
            )
        }
    }
}

@Composable
private fun ChatGptDeviceCodeStep(
    deviceSession: OpenAiDeviceCodeSession?,
    webAuthState: WebAuthState,
    onRetry: () -> Unit,
    onBackToWeb: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalFccColors.current
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onBackToWeb) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
            }
            Text(
                text = "Conectar via Código",
                style = MaterialTheme.typography.titleLarge,
                color = colors.textStrong,
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Fechar")
            }
        }

        if (deviceSession == null) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = colors.accent)
                    Text("Gerando código na OpenAI...", color = colors.muted)
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.panel,
                border = BorderStroke(1.dp, colors.lineStrong),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "1. Copie o código abaixo e abra a página da OpenAI:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.muted,
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.input,
                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.5f)),
                        modifier = Modifier.clickable {
                            clipboard.setText(AnnotatedString(deviceSession.userCode))
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = deviceSession.userCode,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent,
                            )
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copiar código", tint = colors.accent)
                        }
                    }

                    Button(
                        onClick = {
                            clipboard.setText(AnnotatedString(deviceSession.userCode))
                            runCatching { uriHandler.openUri(deviceSession.verificationUrl) }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Copiar código e abrir OpenAI")
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = colors.accent)
                        Text(
                            text = "Aguardando você autorizar no navegador...",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                    }
                }
            }

            if (webAuthState is WebAuthState.Failed) {
                Text(
                    text = webAuthState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.error,
                )
                OutlinedButton(onClick = onRetry, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Gerar novo código")
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun GeminiWebProxyStep(
    webAuthState: WebAuthState,
    onConnectKey: (String) -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalFccColors.current
    val clipboard = LocalClipboardManager.current
    var apiKeyInput by remember { mutableStateOf("") }
    var pageProgress by remember { mutableStateOf(0) }
    val isBusy = webAuthState is WebAuthState.InProgress

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Surface(color = colors.panel, tonalElevation = 2.dp) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Conectar Gemini (Google)",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textStrong,
                        )
                        Text(
                            text = "Entre com sua conta Google, crie e copie a chave API",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onClose) {
                        Icon(Icons.Default.Close, contentDescription = "Fechar")
                    }
                }
                if (pageProgress in 1..99 || isBusy) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = colors.info,
                    )
                }
            }
        }

        // Embedded Google AI Studio Browser
        var webViewRef by remember { mutableStateOf<WebView?>(null) }
        DisposableEffect(Unit) {
            onDispose {
                webViewRef?.stopLoading()
                webViewRef?.destroy()
            }
        }
        AndroidView(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            factory = { ctx ->
                WebView(ctx).apply {
                    webViewRef = this
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.userAgentString = settings.userAgentString.replace("; wv", "")
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            pageProgress = newProgress
                        }
                    }
                    webViewClient = WebViewClient()
                    loadUrl(WebAccountAuthManager.GEMINI_AISTUDIO_KEY_URL)
                }
            },
        )

        // Sticky bottom connect bar
        Surface(
            color = colors.panel,
            border = BorderStroke(1.dp, colors.lineStrong),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (webAuthState is WebAuthState.Failed) {
                    Text(
                        text = webAuthState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        placeholder = { Text("Cole sua chave (AIza...)") },
                        leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gemini_key_input"),
                    )
                    Button(
                        onClick = {
                            val candidate = apiKeyInput.trim().ifBlank {
                                val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                if (pasted.isNotBlank()) apiKeyInput = pasted
                                pasted
                            }
                            onConnectKey(candidate)
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.info),
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("gemini_connect_submit"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = colors.textStrong,
                            )
                        } else {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (apiKeyInput.isBlank()) "Colar e Conectar" else "Conectar")
                        }
                    }
                }
            }
        }
    }
}
