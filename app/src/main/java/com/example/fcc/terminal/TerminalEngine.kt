package com.example.fcc.terminal

import com.example.fcc.config.AssetExtractor
import com.example.fcc.config.SecureConfigStore
import com.example.fcc.model.ProviderCatalog
import com.example.fcc.model.ReasoningPreference
import com.example.fcc.proxy.FccProxyServer
import com.example.fcc.proxy.ProxyServerState
import com.example.fcc.proxy.WireTranslators
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import com.example.fcc.shizuku.ShizukuManager
import com.example.fcc.shizuku.ShizukuStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

enum class TerminalLineKind {
    COMMAND,
    OUTPUT,
    INFO,
    ERROR,
    AGENT,
}

data class TerminalLine(
    val id: Long,
    val text: String,
    val kind: TerminalLineKind = TerminalLineKind.OUTPUT,
)

data class AgentCliSpec(
    val command: String,
    val displayName: String,
    val wireEndpoint: String,
    val description: String,
)

data class TerminalSession(
    val id: String,
    val title: String,
    val cwd: String,
    val lines: List<TerminalLine>,
    val history: List<String> = emptyList(),
    val activeAgent: AgentCliSpec? = null,
    val agentModelOverride: String? = null,
    val agentConversation: List<Pair<String, String>> = emptyList(),
    val isBusy: Boolean = false,
)

class TerminalEngine(
    private val configStore: SecureConfigStore,
    private val assetExtractor: AssetExtractor,
    private val proxyServer: FccProxyServer,
    private val shizukuManager: ShizukuManager,
    private val onStartServerService: () -> Unit,
    private val onStopServerService: () -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lineCounter = 1L
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    private val _sessions = MutableStateFlow(listOf(createInitialSession(1)))
    val sessions: StateFlow<List<TerminalSession>> = _sessions.asStateFlow()

    private val _activeSessionId = MutableStateFlow(_sessions.value.first().id)
    val activeSessionId: StateFlow<String> = _activeSessionId.asStateFlow()

    private fun createInitialSession(number: Int): TerminalSession {
        val home = assetExtractor.workspaceDir.absolutePath
        return TerminalSession(
            id = UUID.randomUUID().toString().take(8),
            title = "tty$number",
            cwd = home,
            lines = listOf(
                nextLine("Free Claude Code Android Terminal (session tty$number)", TerminalLineKind.INFO),
                nextLine("Type 'help' for FCC commands (fcc-server, fcc-claude, fcc-codex, fcc-doctor, shizuku <cmd>).", TerminalLineKind.INFO),
            ),
        )
    }

    private fun nextLine(text: String, kind: TerminalLineKind = TerminalLineKind.OUTPUT): TerminalLine =
        TerminalLine(id = lineCounter++, text = text, kind = kind)

    fun newSession() {
        val nextNum = _sessions.value.size + 1
        val created = createInitialSession(nextNum)
        _sessions.value = _sessions.value + created
        _activeSessionId.value = created.id
    }

    fun selectSession(sessionId: String) {
        if (_sessions.value.any { it.id == sessionId }) {
            _activeSessionId.value = sessionId
        }
    }

    fun closeSession(sessionId: String) {
        val list = _sessions.value
        if (list.size <= 1) {
            // Clear instead of killing last session — never closes app or proxy!
            updateSession(sessionId) { s ->
                s.copy(
                    activeAgent = null,
                    agentConversation = emptyList(),
                    lines = listOf(nextLine("Session reset. Proxy continues running in background.", TerminalLineKind.INFO)),
                )
            }
            return
        }
        val filtered = list.filterNot { it.id == sessionId }
        _sessions.value = filtered
        if (_activeSessionId.value == sessionId) {
            _activeSessionId.value = filtered.last().id
        }
    }

    fun clearActiveSession() {
        val id = _activeSessionId.value
        updateSession(id) { it.copy(lines = emptyList()) }
    }

    fun submitInput(rawInput: String) {
        val sessionId = _activeSessionId.value
        val session = _sessions.value.firstOrNull { it.id == sessionId } ?: return
        val cmd = rawInput.trimEnd('\n', '\r')
        if (cmd.isBlank()) return

        val promptPrefix = session.activeAgent?.let { "[${it.command}]> " } ?: "$ "
        appendLine(sessionId, "$promptPrefix$cmd", TerminalLineKind.COMMAND)
        updateSession(sessionId) { s ->
            val nextHist = (s.history + cmd).takeLast(100)
            s.copy(history = nextHist)
        }

        if (session.activeAgent != null) {
            handleAgentReplInput(sessionId, cmd.trim())
            return
        }

        scope.launch {
            executeShellCommand(sessionId, cmd.trim())
        }
    }

    private fun handleAgentReplInput(sessionId: String, input: String) {
        val session = _sessions.value.firstOrNull { it.id == sessionId } ?: return
        val agent = session.activeAgent ?: return
        when {
            input == "/exit" || input == "/quit" || input == "exit" -> {
                updateSession(sessionId) { it.copy(activeAgent = null, agentModelOverride = null) }
                appendLine(sessionId, "Exited ${agent.command}. Local proxy server remains active.", TerminalLineKind.INFO)
            }
            input == "/clear" -> {
                updateSession(sessionId) { it.copy(agentConversation = emptyList()) }
                appendLine(sessionId, "Cleared conversation context.", TerminalLineKind.INFO)
            }
            input == "/status" -> {
                val cfg = configStore.current()
                val activeModel = session.agentModelOverride ?: cfg.model
                val route = cfg.resolveRoute(activeModel)
                appendLine(
                    sessionId,
                    "Agent: ${agent.displayName}\nProxy: http://127.0.0.1:${cfg.port} (${if (proxyServer.isRunning()) "RUNNING" else "STOPPED"})\nModel: $activeModel -> ${route.primary.fullRef} (effort=${route.primary.reasoning.wireValue})",
                    TerminalLineKind.INFO,
                )
            }
            input.startsWith("/model") -> {
                val arg = input.removePrefix("/model").trim()
                if (arg.isBlank()) {
                    val cur = session.agentModelOverride ?: configStore.current().model
                    appendLine(sessionId, "Current model: $cur\nUsage: /model <provider/model_id> or /model opus|sonnet|haiku|default", TerminalLineKind.INFO)
                } else {
                    if (!arg.equals("opus", true) && !arg.equals("sonnet", true) &&
                        !arg.equals("haiku", true) && !arg.equals("fable", true) &&
                        !arg.equals("default", true) && arg.contains("/")
                    ) {
                        configStore.update { it.copy(model = arg) }
                    }
                    updateSession(sessionId) { it.copy(agentModelOverride = arg) }
                    appendLine(sessionId, "Switched session model to: $arg (no restart required)", TerminalLineKind.INFO)
                }
            }
            input.startsWith("/effort") -> {
                val arg = input.removePrefix("/effort").trim()
                val pref = ReasoningPreference.fromWire(arg)
                if (arg.isBlank()) {
                    appendLine(sessionId, "Current effort: ${configStore.current().reasoningPolicy.wireValue}\nOptions: off, client, low, medium, high, max", TerminalLineKind.INFO)
                } else {
                    configStore.update { it.copy(reasoningPolicy = pref) }
                    appendLine(sessionId, "Reasoning effort set to: ${pref.wireValue}", TerminalLineKind.INFO)
                }
            }
            input == "/help" -> {
                appendLine(
                    sessionId,
                    "REPL Commands: /model <ref>, /effort <lvl>, /status, /clear, /exit\nAny other text is sent to ${agent.displayName} via http://127.0.0.1:${configStore.current().port}${agent.wireEndpoint}",
                    TerminalLineKind.INFO,
                )
            }
            else -> {
                scope.launch { dispatchAgentMessage(sessionId, agent, input) }
            }
        }
    }

    private fun dispatchAgentMessage(sessionId: String, agent: AgentCliSpec, prompt: String) {
        updateSession(sessionId) { it.copy(isBusy = true) }
        try {
            if (!proxyServer.isRunning()) {
                appendLine(sessionId, "Proxy server is stopped; starting locally on port ${configStore.current().port}...", TerminalLineKind.INFO)
                onStartServerService()
                Thread.sleep(500)
            }
            val cfg = configStore.current()
            val session = _sessions.value.firstOrNull { it.id == sessionId } ?: return
            val modelRef = session.agentModelOverride ?: cfg.model
            val history = session.agentConversation + ("user" to prompt)

            val reqUrl = "http://127.0.0.1:${cfg.port}${agent.wireEndpoint}"
            val jsonMedia = "application/json; charset=utf-8".toMediaType()
            val payload = if (agent.wireEndpoint == "/v1/responses") {
                buildJsonObject {
                    put("model", modelRef)
                    put("input", history.joinToString("\n\n") { (r, t) -> "$r: $t" })
                    put("stream", false)
                }
            } else {
                buildJsonObject {
                    put("model", modelRef)
                    put("max_tokens", 4096)
                    put("stream", false)
                    put("messages", buildJsonArray {
                        history.forEach { (r, t) ->
                            add(buildJsonObject { put("role", r); put("content", t) })
                        }
                    })
                }
            }

            val reqBuilder = Request.Builder()
                .url(reqUrl)
                .post(payload.toString().toRequestBody(jsonMedia))
            if (cfg.proxyAuthEnabled && cfg.proxyAuthToken.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer ${cfg.proxyAuthToken}")
                reqBuilder.header("x-api-key", cfg.proxyAuthToken)
            }

            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    appendLine(sessionId, "HTTP ${resp.code}: $raw", TerminalLineKind.ERROR)
                    return
                }
                val obj = WireTranslators.parseObject(raw)
                val text = if (agent.wireEndpoint == "/v1/responses") {
                    obj["output_text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                } else {
                    (obj["content"] as? JsonArray)
                        ?.mapNotNull { block ->
                            val b = block as? JsonObject ?: return@mapNotNull null
                            when (b["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
                                "thinking" -> "[thinking]\n${b["thinking"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()}\n"
                                "text" -> b["text"]?.jsonPrimitiveOrNull()?.contentOrNull
                                else -> null
                            }
                        }?.joinToString("\n")
                        .orEmpty()
                }.ifBlank { raw }

                appendLine(sessionId, text, TerminalLineKind.AGENT)
                updateSession(sessionId) { s ->
                    s.copy(agentConversation = (history + ("assistant" to text)).takeLast(24))
                }
            }
        } catch (e: Exception) {
            appendLine(sessionId, "Agent request failed: ${e.message}", TerminalLineKind.ERROR)
        } finally {
            updateSession(sessionId) { it.copy(isBusy = false) }
        }
    }

    private suspend fun executeShellCommand(sessionId: String, cmdLine: String) {
        val parts = tokenizeCommand(cmdLine)
        if (parts.isEmpty()) return
        val bin = parts.first()
        val args = parts.drop(1)

        // Check if command is one of the 13 FCC agent launchers
        AGENT_CLI_SPECS[bin]?.let { agent ->
            val modelArgIdx = args.indexOfFirst { it == "--model" || it == "-m" }
            val modelArg = if (modelArgIdx >= 0 && modelArgIdx + 1 < args.size) args[modelArgIdx + 1] else null
            if (!proxyServer.isRunning()) {
                onStartServerService()
            }
            val cfg = configStore.current()
            val activeModel = modelArg ?: cfg.model
            updateSession(sessionId) {
                it.copy(
                    activeAgent = agent,
                    agentModelOverride = modelArg,
                    agentConversation = emptyList(),
                )
            }
            appendLine(
                sessionId,
                "Launched ${agent.displayName} ($bin)\nEndpoint: http://127.0.0.1:${cfg.port}${agent.wireEndpoint}\nModel: $activeModel\nType a message or /model, /effort, /status, /clear, /exit",
                TerminalLineKind.INFO,
            )
            return
        }

        when (bin) {
            "help" -> appendLine(sessionId, HELP_TEXT, TerminalLineKind.INFO)
            "clear" -> updateSession(sessionId) { it.copy(lines = emptyList()) }
            "pwd" -> {
                val cwd = _sessions.value.firstOrNull { it.id == sessionId }?.cwd.orEmpty()
                appendLine(sessionId, cwd)
            }
            "cd" -> {
                val session = _sessions.value.firstOrNull { it.id == sessionId } ?: return
                val target = args.firstOrNull() ?: assetExtractor.workspaceDir.absolutePath
                val resolved = if (target.startsWith("/")) File(target) else File(session.cwd, target).canonicalFile
                if (resolved.isDirectory) {
                    updateSession(sessionId) { it.copy(cwd = resolved.absolutePath) }
                } else {
                    appendLine(sessionId, "cd: no such directory: ${resolved.absolutePath}", TerminalLineKind.ERROR)
                }
            }
            "ls" -> {
                val session = _sessions.value.firstOrNull { it.id == sessionId } ?: return
                val dir = args.firstOrNull()?.let { if (it.startsWith("/")) File(it) else File(session.cwd, it) }
                    ?: File(session.cwd)
                val list = dir.listFiles()?.sortedBy { it.name }
                if (list == null) {
                    appendLine(sessionId, "ls: cannot access ${dir.absolutePath}", TerminalLineKind.ERROR)
                } else {
                    appendLine(
                        sessionId,
                        list.joinToString("\n") { f -> if (f.isDirectory) "${f.name}/" else "${f.name} (${f.length()} B)" }
                            .ifBlank { "(empty)" },
                    )
                }
            }
            "cat" -> {
                val session = _sessions.value.firstOrNull { it.id == sessionId } ?: return
                val target = args.firstOrNull()
                if (target == null) {
                    appendLine(sessionId, "Usage: cat <file>", TerminalLineKind.ERROR)
                } else {
                    val file = if (target.startsWith("/")) File(target) else File(session.cwd, target)
                    if (file.isFile) {
                        appendLine(sessionId, file.readText().take(8000))
                    } else {
                        appendLine(sessionId, "cat: file not found: ${file.absolutePath}", TerminalLineKind.ERROR)
                    }
                }
            }
            "echo" -> appendLine(sessionId, args.joinToString(" "))
            "env" -> {
                val cfg = configStore.current()
                appendLine(
                    sessionId,
                    buildString {
                        appendLine("ANTHROPIC_BASE_URL=http://127.0.0.1:${cfg.port}")
                        appendLine("OPENAI_BASE_URL=http://127.0.0.1:${cfg.port}/v1")
                        appendLine("FCC_PORT=${cfg.port}")
                        appendLine("FCC_AUTH_ENABLED=${cfg.proxyAuthEnabled}")
                        appendLine("MODEL=${cfg.model}")
                        appendLine("HOME=${assetExtractor.workspaceDir.absolutePath}")
                    }.trimEnd(),
                )
            }
            "fcc-server" -> handleFccServerCmd(sessionId, args)
            "fcc-doctor" -> handleFccDoctorCmd(sessionId)
            "curl" -> handleCurlCmd(sessionId, args)
            "shizuku" -> {
                val shellCmd = cmdLine.removePrefix("shizuku").trim()
                if (shellCmd.isBlank()) {
                    appendLine(sessionId, "Shizuku status: ${shizukuManager.refreshStatus().label}", TerminalLineKind.INFO)
                } else {
                    runViaShizukuOrFallback(sessionId, shellCmd)
                }
            }
            else -> runViaShizukuOrFallback(sessionId, cmdLine)
        }
    }

    private fun handleFccServerCmd(sessionId: String, args: List<String>) {
        val sub = args.firstOrNull()?.lowercase() ?: "status"
        when (sub) {
            "start" -> {
                onStartServerService()
                appendLine(sessionId, "Requested proxy server start on http://127.0.0.1:${configStore.current().port}", TerminalLineKind.INFO)
            }
            "stop" -> {
                onStopServerService()
                appendLine(sessionId, "Requested proxy server stop.", TerminalLineKind.INFO)
            }
            "restart" -> {
                proxyServer.restart()
                appendLine(sessionId, "Proxy restarted on http://127.0.0.1:${configStore.current().port}", TerminalLineKind.INFO)
            }
            else -> {
                val st = proxyServer.state.value
                val text = when (st) {
                    is ProxyServerState.Running -> "RUNNING on http://${st.host}:${st.port}"
                    is ProxyServerState.Starting -> "STARTING on ${st.host}:${st.port}"
                    is ProxyServerState.Error -> "ERROR: ${st.message}"
                    ProxyServerState.Stopped -> "STOPPED"
                }
                appendLine(sessionId, "fcc-server status: $text", TerminalLineKind.INFO)
            }
        }
    }

    private fun handleFccDoctorCmd(sessionId: String) {
        val cfg = configStore.current()
        val configuredProviders = ProviderCatalog.ALL.filter { it.isConfigured(cfg) }
        val shizuku = shizukuManager.refreshStatus()
        val adminHtmlExists = assetExtractor.readAssetText("admin_static/index.html") != null
        appendLine(
            sessionId,
            buildString {
                appendLine("=== fcc-doctor ===")
                appendLine("Proxy Server : ${if (proxyServer.isRunning()) "RUNNING" else "STOPPED"} (127.0.0.1:${cfg.port})")
                appendLine("Proxy Auth   : ${if (cfg.proxyAuthEnabled) "ENABLED" else "DISABLED"}")
                appendLine("Active Model : ${cfg.model}")
                appendLine("Fallbacks    : ${cfg.modelFallbacks.size}")
                appendLine("Providers OK : ${configuredProviders.size}/${ProviderCatalog.ALL.size} (${configuredProviders.joinToString { it.providerId }.ifBlank { "none" }})")
                appendLine("Shizuku      : ${shizuku.label}")
                appendLine("Admin Web UI : ${if (adminHtmlExists) "READY (/admin)" else "MISSING"}")
                appendLine("Workspace    : ${assetExtractor.workspaceDir.absolutePath}")
            }.trimEnd(),
            TerminalLineKind.INFO,
        )
    }

    private fun handleCurlCmd(sessionId: String, args: List<String>) {
        val url = args.lastOrNull { it.startsWith("http://") || it.startsWith("https://") }
        if (url == null) {
            appendLine(sessionId, "Usage: curl [-s] <http://127.0.0.1:8082/health>", TerminalLineKind.ERROR)
            return
        }
        val cfg = configStore.current()
        val reqBuilder = Request.Builder().url(url).get()
        if (url.contains("127.0.0.1") || url.contains("localhost")) {
            if (cfg.proxyAuthEnabled && cfg.proxyAuthToken.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer ${cfg.proxyAuthToken}")
            }
        }
        runCatching {
            httpClient.newCall(reqBuilder.build()).execute().use { r ->
                appendLine(sessionId, "HTTP ${r.code}\n${r.body?.string().orEmpty().take(4000)}")
            }
        }.onFailure { err ->
            appendLine(sessionId, "curl error: ${err.message}", TerminalLineKind.ERROR)
        }
    }

    private suspend fun runViaShizukuOrFallback(sessionId: String, shellCmd: String) {
        val session = _sessions.value.firstOrNull { it.id == sessionId } ?: return
        val status = shizukuManager.refreshStatus()
        if (status is ShizukuStatus.Ready) {
            val res = shizukuManager.executeShell(shellCmd, cwd = session.cwd, timeoutMs = 15_000L)
            if (res.stdout.isNotBlank()) appendLine(sessionId, res.stdout.trimEnd())
            if (res.stderr.isNotBlank()) appendLine(sessionId, res.stderr.trimEnd(), TerminalLineKind.ERROR)
            if (res.exitCode != 0) appendLine(sessionId, "[exit ${res.exitCode}]", TerminalLineKind.INFO)
            return
        }
        // Fallback to unprivileged app ProcessBuilder
        runCatching {
            val proc = ProcessBuilder("sh", "-c", shellCmd)
                .directory(File(session.cwd))
                .start()
            val out = proc.inputStream.bufferedReader().readText()
            val err = proc.errorStream.bufferedReader().readText()
            val code = proc.waitFor()
            if (out.isNotBlank()) appendLine(sessionId, out.trimEnd())
            if (err.isNotBlank()) appendLine(sessionId, err.trimEnd(), TerminalLineKind.ERROR)
            if (code != 0) appendLine(sessionId, "[exit $code]", TerminalLineKind.INFO)
        }.onFailure { err ->
            appendLine(sessionId, "Command error: ${err.message}", TerminalLineKind.ERROR)
        }
    }

    private fun appendLine(sessionId: String, text: String, kind: TerminalLineKind = TerminalLineKind.OUTPUT) {
        updateSession(sessionId) { s ->
            s.copy(lines = (s.lines + nextLine(text, kind)).takeLast(500))
        }
    }

    private fun updateSession(sessionId: String, transform: (TerminalSession) -> TerminalSession) {
        _sessions.value = _sessions.value.map { if (it.id == sessionId) transform(it) else it }
    }

    private fun tokenizeCommand(input: String): List<String> {
        val tokens = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuote: Char? = null
        for (ch in input) {
            when {
                inQuote != null -> if (ch == inQuote) inQuote = null else cur.append(ch)
                ch == '\'' || ch == '"' -> inQuote = ch
                ch.isWhitespace() -> if (cur.isNotEmpty()) {
                    tokens += cur.toString()
                    cur.clear()
                }
                else -> cur.append(ch)
            }
        }
        if (cur.isNotEmpty()) tokens += cur.toString()
        return tokens
    }

    companion object {
        val AGENT_CLI_SPECS: Map<String, AgentCliSpec> = listOf(
            AgentCliSpec("fcc-claude", "Claude Code CLI", "/v1/messages", "Anthropic Messages agent shell"),
            AgentCliSpec("fcc-codex", "OpenAI Codex CLI", "/v1/responses", "OpenAI Responses agent shell"),
            AgentCliSpec("fcc-pi", "Pi CLI", "/v1/messages", "Pi coding agent"),
            AgentCliSpec("fcc-opencode", "OpenCode CLI", "/v1/messages", "OpenCode terminal agent"),
            AgentCliSpec("fcc-cline", "Cline CLI", "/v1/messages", "Cline agent"),
            AgentCliSpec("fcc-hermes", "Hermes Agent", "/v1/messages", "Hermes agent"),
            AgentCliSpec("fcc-dsh", "DeepSeek Harness", "/v1/messages", "DeepSeek Harness CLI"),
            AgentCliSpec("fcc-grok", "Grok CLI", "/v1/messages", "xAI Grok compatible CLI"),
            AgentCliSpec("fcc-muse", "Muse Code", "/v1/messages", "Muse Code CLI"),
            AgentCliSpec("fcc-agy", "Antigravity CLI", "/v1/messages", "AGY CLI"),
            AgentCliSpec("fcc-aider", "Aider CLI", "/v1/chat/completions", "Aider git-pair programming shell"),
        ).associateBy { it.command }

        private val HELP_TEXT = """
            FCC Commands:
              fcc-server [start|stop|restart|status]
              fcc-doctor
              fcc-claude | fcc-codex | fcc-opencode | fcc-pi | fcc-cline
              fcc-hermes | fcc-dsh | fcc-grok | fcc-muse | fcc-agy | fcc-aider
            Shell & Shizuku:
              shizuku <cmd>   Run command at uid 2000 via Shizuku
              pwd, cd, ls, cat, env, curl, echo, clear
        """.trimIndent()
    }
}
