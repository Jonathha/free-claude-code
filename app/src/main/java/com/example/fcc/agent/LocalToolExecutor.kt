package com.example.fcc.agent

import com.example.fcc.config.AssetExtractor
import com.example.fcc.secrets.SecretBroker
import com.example.fcc.secrets.SecretInjector
import com.example.fcc.secrets.SecretRedactor
import com.example.fcc.secrets.SecretRequestOutcome
import com.example.fcc.secrets.SecretSpecParser
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

class LocalToolExecutor(
    private val assetExtractor: AssetExtractor,
    private val terminalBridge: AgentTerminalBridge,
    private val secretBroker: SecretBroker,
    private val secretInjector: SecretInjector,
    private val secretRedactor: SecretRedactor,
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()

    private val secretHttp = http.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    fun describePendingStep(toolName: String, args: JsonObject): Triple<String, String, AgentStepIconKind> {
        return when (toolName) {
            "get_environment_capabilities" -> Triple(
                "Verificando capacidades do ambiente",
                "Workspace, binários e Shizuku",
                AgentStepIconKind.SHIELD,
            )
            "run_terminal_command" -> {
                val cmd = args["command"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty().trim()
                val preview = cmd.lineSequence().firstOrNull().orEmpty().take(48)
                val viaShizuku = args["use_shizuku"]?.jsonPrimitiveOrNull()?.booleanOrNull == true
                Triple(
                    if (viaShizuku) "Executando via Shizuku" else "Executando comando local",
                    preview,
                    AgentStepIconKind.TERMINAL,
                )
            }
            "list_directory" -> {
                val path = args["path"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "."
                Triple("Listando arquivos", path, AgentStepIconKind.FILE)
            }
            "read_file" -> {
                val path = args["path"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                Triple("Lendo arquivo", File(path).name.ifBlank { path }, AgentStepIconKind.FILE)
            }
            "write_file" -> {
                val path = args["path"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                Triple("Escrevendo ${File(path).name.ifBlank { "arquivo" }}", path, AgentStepIconKind.FILE)
            }
            "search_files" -> {
                val q = args["query"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                Triple("Buscando no workspace", q.take(40), AgentStepIconKind.SEARCH)
            }
            "inspect_device_info" -> Triple(
                "Inspecionando dispositivo Android",
                "Sistema, memória e permissões",
                AgentStepIconKind.DEVICE,
            )
            "fetch_url" -> {
                val url = args["url"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                Triple("Acessando a internet", url.take(60), AgentStepIconKind.SEARCH)
            }
            "publish_preview" -> {
                val title = args["title"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty().ifBlank { "prévia" }
                Triple("Publicando $title", "Gerando prévia interativa", AgentStepIconKind.PREVIEW)
            }
            "request_secret" -> Triple(
                "Aguardando credenciais do usuário",
                "Formulário seguro de credenciais",
                AgentStepIconKind.SHIELD,
            )
            else -> Triple("Executando $toolName", "", AgentStepIconKind.THINKING)
        }
    }

    suspend fun execute(toolName: String, args: JsonObject): ToolExecutionResult = withContext(Dispatchers.IO) {
        val result = when (toolName) {
            "get_environment_capabilities" -> executeCapabilities()
            "run_terminal_command" -> executeTerminal(args)
            "list_directory" -> executeListDirectory(args)
            "read_file" -> executeReadFile(args)
            "write_file" -> executeWriteFile(args)
            "search_files" -> executeSearchFiles(args)
            "inspect_device_info" -> executeInspectDevice()
            "fetch_url" -> executeFetchUrl(args)
            "publish_preview" -> executePublishPreview(args)
            "request_secret" -> executeRequestSecret(args)
            else -> ToolExecutionResult(
                ok = false,
                output = "Ferramenta desconhecida ou não implementada: $toolName",
                stepTitle = "Ferramenta indisponível",
                stepDetail = toolName,
            )
        }
        result.copy(
            output = secretRedactor.redact(result.output),
            stepTitle = secretRedactor.redact(result.stepTitle),
            stepDetail = secretRedactor.redact(result.stepDetail),
        )
    }

    private suspend fun executeRequestSecret(args: JsonObject): ToolExecutionResult {
        val parsed = SecretSpecParser.parse(args)
        val spec = parsed.spec ?: return ToolExecutionResult(
            ok = false,
            output = parsed.error ?: "Pedido de credencial inválido.",
            stepTitle = "Pedido de credencial inválido",
        )

        val fieldsToRequest = runCatching {
            spec.fields.filter { spec.replace || !secretBroker.contains(it.name) }
        }.getOrElse {
            return ToolExecutionResult(
                ok = false,
                output = "Não foi possível acessar o cofre criptografado. Nenhuma credencial foi alterada.",
                stepTitle = "Cofre indisponível",
            )
        }
        if (fieldsToRequest.isEmpty()) {
            val names = spec.fields.joinToString(", ") { it.name }
            return ToolExecutionResult(
                ok = true,
                output = "Credenciais já cadastradas: $names. Nenhum valor foi disponibilizado ao modelo.",
                stepTitle = "Credenciais disponíveis",
                stepDetail = names,
            )
        }

        return when (val outcome = secretBroker.request(spec.copy(fields = fieldsToRequest))) {
            is SecretRequestOutcome.Saved -> {
                val names = outcome.names.joinToString(", ")
                ToolExecutionResult(
                    ok = true,
                    output = "Credenciais salvas com segurança: $names. Os valores permanecem no cofre e não foram retornados.",
                    stepTitle = "Credenciais salvas",
                    stepDetail = names,
                )
            }
            SecretRequestOutcome.Cancelled -> ToolExecutionResult(
                ok = false,
                output = "O usuário cancelou a solicitação de credenciais.",
                stepTitle = "Solicitação cancelada",
            )
        }
    }

    private suspend fun executeCapabilities(): ToolExecutionResult {
        val snap = terminalBridge.probeCapabilities()
        val json = buildJsonObject {
            put("workspace_path", snap.workspacePath)
            put("current_working_dir", snap.currentWorkingDir)
            put("shizuku_ready", snap.shizukuReady)
            put("shizuku_status", snap.shizukuStatusLabel)
            if (snap.shizukuUid != null) put("shizuku_uid", snap.shizukuUid)
            put("available_binaries", buildJsonArray {
                snap.availableBinaries.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) }
            })
            put("device_model", snap.deviceModel)
            put("android_sdk", snap.androidSdkInt)
            put("free_space_mb", snap.freeSpaceMb)
            put("proxy_running", snap.proxyRunning)
            put("proxy_port", snap.proxyPort)
            put("active_model", snap.activeModelRef)
        }
        return ToolExecutionResult(
            ok = true,
            output = json.toString(),
            stepTitle = "Capacidades verificadas",
            stepDetail = if (snap.shizukuReady) "Shizuku ativo (uid ${snap.shizukuUid})" else snap.shizukuStatusLabel,
        )
    }

    private suspend fun executeTerminal(args: JsonObject): ToolExecutionResult {
        val cmd = args["command"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
        if (cmd.isEmpty()) {
            return ToolExecutionResult(
                ok = false,
                output = "Erro de validação: argumento obrigatório 'command' está vazio.",
                stepTitle = "Comando inválido",
            )
        }
        val cwd = args["cwd"]?.jsonPrimitiveOrNull()?.contentOrNull
        val useShizuku = args["use_shizuku"]?.jsonPrimitiveOrNull()?.booleanOrNull ?: false
        val timeoutMs = args["timeout_ms"]?.jsonPrimitiveOrNull()?.longOrNull ?: 15_000L

        val hasSensitiveSecrets = runCatching { secretBroker.hasSensitiveSecrets() }.getOrDefault(true)
        if (hasSensitiveSecrets) {
            if (!useShizuku) {
                return ToolExecutionResult(
                    ok = false,
                    output = "Terminal local bloqueado enquanto existem credenciais confidenciais no cofre. Para proteger os valores, use apenas Shizuku com UID shell (2000) ou remova as credenciais antes de usar o terminal local.",
                    stepTitle = "Terminal local bloqueado",
                )
            }
            val capabilities = terminalBridge.probeCapabilities()
            if (!capabilities.shizukuReady || capabilities.shizukuUid != 2000) {
                return ToolExecutionResult(
                    ok = false,
                    output = "O terminal só pode ser usado via Shizuku UID 2000 enquanto houver credenciais confidenciais salvas. Nenhum comando foi executado.",
                    stepTitle = "Isolamento do terminal indisponível",
                )
            }
        }

        val res = terminalBridge.executeCommand(
            command = cmd,
            cwdOverride = cwd,
            useShizuku = useShizuku,
            timeoutMs = timeoutMs,
        )
        val payload = buildJsonObject {
            put("exit_code", res.exitCode)
            put("cwd", res.cwd)
            put("used_shizuku", res.usedShizuku)
            if (res.uid != null) put("uid", res.uid)
            put("timed_out", res.timedOut)
            put("stdout", res.stdout)
            put("stderr", res.stderr)
        }
        val ok = res.exitCode == 0 && !res.blockedByPolicy
        return ToolExecutionResult(
            ok = ok,
            output = payload.toString(),
            isError = !ok,
            stepTitle = if (ok) "Comando concluído" else "Comando retornou código ${res.exitCode}",
            stepDetail = cmd.lineSequence().firstOrNull().orEmpty().take(60),
        )
    }

    private fun executeListDirectory(args: JsonObject): ToolExecutionResult {
        val rawPath = args["path"]?.jsonPrimitiveOrNull()?.contentOrNull
        val depth = (args["max_depth"]?.jsonPrimitiveOrNull()?.intOrNull ?: 1).coerceIn(1, 3)
        val dir = resolveReadablePath(rawPath)
        if (dir == null || !dir.exists() || !dir.isDirectory) {
            return ToolExecutionResult(
                ok = false,
                output = "Diretório não encontrado ou inacessível: ${rawPath ?: terminalBridge.currentWorkingDirectory()}",
                stepTitle = "Falha ao listar diretório",
            )
        }
        val lines = mutableListOf<String>()
        fun walk(current: File, currentDepth: Int, prefix: String) {
            if (lines.size >= 250) return
            val children = current.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() })).orEmpty()
            for (child in children) {
                if (terminalBridge.isSensitivePath(child)) continue
                if (lines.size >= 250) {
                    lines += "... [listagem truncada em 250 itens]"
                    return
                }
                if (child.isDirectory) {
                    lines += "$prefix${child.name}/"
                    if (currentDepth < depth) {
                        walk(child, currentDepth + 1, "$prefix  ")
                    }
                } else {
                    lines += "$prefix${child.name} (${child.length()} B)"
                }
            }
        }
        walk(dir, 1, "")
        val out = buildString {
            appendLine("Diretório: ${dir.absolutePath}")
            if (lines.isEmpty()) append("(vazio)")
            else lines.forEach { appendLine(it) }
        }.trimEnd()
        return ToolExecutionResult(
            ok = true,
            output = out,
            stepTitle = "Diretório listado",
            stepDetail = "${lines.size} item(ns) em ${dir.name}",
        )
    }

    private fun executeReadFile(args: JsonObject): ToolExecutionResult {
        val rawPath = args["path"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
        if (rawPath.isEmpty()) {
            return ToolExecutionResult(false, "Erro de validação: argumento 'path' é obrigatório.", stepTitle = "Caminho ausente")
        }
        val file = resolveReadablePath(rawPath)
        if (file == null || !file.exists() || !file.isFile) {
            return ToolExecutionResult(false, "Arquivo não encontrado ou restrito: $rawPath", stepTitle = "Arquivo não encontrado")
        }
        if (file.length() > 512 * 1024) {
            return ToolExecutionResult(
                ok = false,
                output = "Arquivo muito grande (${file.length()} bytes). Use comandos com head/tail/grep para ler trechos específicos.",
                stepTitle = "Arquivo muito grande",
            )
        }
        val startLine = (args["start_line"]?.jsonPrimitiveOrNull()?.intOrNull ?: 1).coerceAtLeast(1)
        val endLine = (args["end_line"]?.jsonPrimitiveOrNull()?.intOrNull ?: (startLine + 249)).coerceAtLeast(startLine)

        val allLines = file.readLines(Charsets.UTF_8)
        val fromIdx = (startLine - 1).coerceAtMost(allLines.size)
        val toIdx = endLine.coerceAtMost(allLines.size)
        val slice = allLines.subList(fromIdx, toIdx)
        val formatted = buildString {
            appendLine("Arquivo: ${file.absolutePath} (linhas ${if (slice.isEmpty()) 0 else startLine}..${fromIdx + slice.size} de ${allLines.size})")
            slice.forEachIndexed { idx, line ->
                appendLine("${startLine + idx}: $line")
            }
        }.trimEnd().take(16_000)

        return ToolExecutionResult(
            ok = true,
            output = formatted,
            stepTitle = "Arquivo lido",
            stepDetail = file.name,
        )
    }

    private fun executeWriteFile(args: JsonObject): ToolExecutionResult {
        val rawPath = args["path"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
        val content = args["content"]?.jsonPrimitiveOrNull()?.contentOrNull
        if (rawPath.isEmpty() || content == null) {
            return ToolExecutionResult(false, "Erro de validação: 'path' e 'content' são obrigatórios.", stepTitle = "Argumentos inválidos")
        }
        val target = resolveWritableWorkspacePath(rawPath)
            ?: return ToolExecutionResult(
                ok = false,
                output = "Caminho de escrita inválido: $rawPath",
                stepTitle = "Caminho inválido",
            )

        return runCatching {
            target.parentFile?.mkdirs()
            target.writeText(content, Charsets.UTF_8)
            val bytes = target.length()
            ToolExecutionResult(
                ok = true,
                output = "Arquivo gravado com sucesso: ${target.absolutePath} ($bytes bytes).",
                stepTitle = "Arquivo salvo",
                stepDetail = "${target.name} ($bytes B)",
            )
        }.getOrElse { err ->
            ToolExecutionResult(
                ok = false,
                output = "Falha ao gravar arquivo: ${err.message}",
                stepTitle = "Erro ao salvar arquivo",
            )
        }
    }

    private fun executeSearchFiles(args: JsonObject): ToolExecutionResult {
        val query = args["query"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
        if (query.isEmpty()) {
            return ToolExecutionResult(false, "Erro de validação: argumento 'query' é obrigatório.", stepTitle = "Busca inválida")
        }
        val root = resolveReadablePath(args["path"]?.jsonPrimitiveOrNull()?.contentOrNull)
            ?: assetExtractor.workspaceDir
        if (!root.exists() || !root.isDirectory) {
            return ToolExecutionResult(false, "Diretório de busca inválido: ${root.absolutePath}", stepTitle = "Diretório inválido")
        }
        val matches = mutableListOf<String>()
        var filesVisited = 0

        fun visit(dir: File) {
            if (matches.size >= 80 || filesVisited >= 400) return
            val children = dir.listFiles().orEmpty()
            for (child in children) {
                if (matches.size >= 80 || filesVisited >= 400) return
                if (terminalBridge.isSensitivePath(child)) continue
                if (child.isDirectory) {
                    visit(child)
                } else {
                    filesVisited++
                    if (child.name.contains(query, ignoreCase = true)) {
                        matches += "[arquivo] ${child.absolutePath}"
                    }
                    if (child.length() <= 128 * 1024) {
                        runCatching {
                            child.bufferedReader(Charsets.UTF_8).useLines { seq ->
                                seq.forEachIndexed { idx, line ->
                                    if (matches.size < 80 && line.contains(query, ignoreCase = true)) {
                                        matches += "${child.absolutePath}:${idx + 1}: ${line.trim().take(120)}"
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        visit(root)

        val out = if (matches.isEmpty()) {
            "Nenhuma ocorrência encontrada para '$query' em ${root.absolutePath}."
        } else {
            matches.joinToString("\n")
        }
        return ToolExecutionResult(
            ok = true,
            output = out,
            stepTitle = "Busca concluída",
            stepDetail = "${matches.size} resultado(s) para '$query'",
        )
    }

    private suspend fun executeInspectDevice(): ToolExecutionResult {
        val snap = terminalBridge.probeCapabilities()
        val info = buildJsonObject {
            put("device_model", snap.deviceModel)
            put("android_sdk_int", snap.androidSdkInt)
            put("supported_abis", buildJsonArray {
                snap.supportedAbis.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) }
            })
            put("free_storage_mb", snap.freeSpaceMb)
            put("workspace_dir", snap.workspacePath)
            put("shizuku_status", snap.shizukuStatusLabel)
            put("shizuku_ready", snap.shizukuReady)
            if (snap.shizukuUid != null) put("shizuku_uid", snap.shizukuUid)
            put("local_proxy_running", snap.proxyRunning)
            put("local_proxy_url", "http://127.0.0.1:${snap.proxyPort}")
        }
        return ToolExecutionResult(
            ok = true,
            output = info.toString(),
            stepTitle = "Diagnóstico do dispositivo",
            stepDetail = "${snap.deviceModel} • Android SDK ${snap.androidSdkInt}",
        )
    }

    private fun executeFetchUrl(args: JsonObject): ToolExecutionResult {
        val url = args["url"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
        if (url.isEmpty()) {
            return ToolExecutionResult(false, "Erro de validação: argumento 'url' é obrigatório.", stepTitle = "URL ausente")
        }
        val method = (args["method"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "GET").trim().uppercase()
        if (method !in setOf("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE")) {
            return ToolExecutionResult(false, "Método HTTP não permitido.", stepTitle = "Método inválido")
        }
        val bodyText = args["body"]?.jsonPrimitiveOrNull()?.contentOrNull
        val rawHeaders = (args["headers"] as? JsonObject)?.mapNotNull { (name, value) ->
            value.jsonPrimitiveOrNull()?.contentOrNull?.let { name to it }
        }?.toMap().orEmpty()
        val hasSecretPlaceholders = SECRET_PLACEHOLDER_PATTERN.containsMatchIn(
            rawHeaders.values.joinToString("\n") + "\n" + bodyText.orEmpty()
        )
        val resolved = if (hasSecretPlaceholders) {
            val result = secretInjector.resolveHttp(url, rawHeaders, bodyText)
            result.request ?: return ToolExecutionResult(
                ok = false,
                output = result.error ?: "A credencial não foi autorizada para esta requisição.",
                stepTitle = "Credencial não autorizada",
                stepDetail = url.take(60),
            )
        } else {
            com.example.fcc.secrets.SecretHttpRequest(url, rawHeaders, bodyText)
        }

        val httpClient = if (hasSecretPlaceholders) secretHttp else http
        return runCatching {
            val builder = Request.Builder().url(resolved.url)
            resolved.headers.forEach { (name, value) -> builder.header(name, value) }
            val contentType = resolved.headers.entries
                .firstOrNull { it.key.equals("content-type", ignoreCase = true) }
                ?.value ?: "text/plain; charset=utf-8"
            val body = when {
                resolved.body != null -> resolved.body.toRequestBody(contentType.toMediaTypeOrNull())
                method == "POST" || method == "PUT" || method == "PATCH" -> "".toRequestBody(null)
                else -> null
            }
            builder.method(method, body)
            httpClient.newCall(builder.build()).execute().use { resp ->
                val text = resp.peekBody(64 * 1024L).string().take(16_000)
                val payload = buildJsonObject {
                    put("status", resp.code)
                    put("final_url", resp.request.url.toString())
                    put("content_type", resp.header("Content-Type").orEmpty())
                    put("body", secretRedactor.redact(text))
                }
                ToolExecutionResult(
                    ok = resp.isSuccessful,
                    output = payload.toString(),
                    stepTitle = if (resp.isSuccessful) "Página acessada" else "HTTP ${resp.code}",
                    stepDetail = url.take(60),
                )
            }
        }.getOrElse { err ->
            ToolExecutionResult(
                ok = false,
                output = secretRedactor.redact("Falha na requisição: ${err.message ?: err.javaClass.simpleName}"),
                stepTitle = "Erro de rede",
                stepDetail = url.take(60),
            )
        }
    }

    private companion object {
        val SECRET_PLACEHOLDER_PATTERN = Regex("\\{\\{secret:[A-Z][A-Z0-9_]{0,63}}}")
    }

    private fun executePublishPreview(args: JsonObject): ToolExecutionResult {
        val title = args["title"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
            .ifBlank { "Prévia" }
        val html = args["html"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
        if (html.isBlank()) {
            return ToolExecutionResult(false, "Erro de validação: 'html' não pode estar vazio.", stepTitle = "Prévia inválida")
        }
        val rawName = args["filename"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
            .ifBlank { "preview_${UUID.randomUUID().toString().take(8)}.html" }
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val safeName = if (rawName.endsWith(".html", ignoreCase = true)) rawName else "$rawName.html"

        val previewDir = File(assetExtractor.workspaceDir, "previews").apply { mkdirs() }
        val outFile = File(previewDir, safeName)
        return runCatching {
            outFile.writeText(html, Charsets.UTF_8)
            val artifact = PreviewArtifactRecord(
                title = title,
                filePath = outFile.absolutePath,
                htmlContent = html,
            )
            ToolExecutionResult(
                ok = true,
                output = "Prévia '$title' publicada com sucesso em ${outFile.absolutePath} (${outFile.length()} bytes). O cartão clicável já está disponível para o usuário.",
                stepTitle = "Publicou $title",
                stepDetail = safeName,
                previewArtifact = artifact,
            )
        }.getOrElse { err ->
            ToolExecutionResult(
                ok = false,
                output = "Falha ao salvar prévia: ${err.message}",
                stepTitle = "Erro ao publicar prévia",
            )
        }
    }

    private fun resolveReadablePath(rawPath: String?): File? {
        val base = File(terminalBridge.currentWorkingDirectory())
        val candidate = if (rawPath.isNullOrBlank()) {
            base
        } else {
            val expanded = if (rawPath == "~" || rawPath.startsWith("~/")) {
                assetExtractor.workspaceDir.absolutePath + rawPath.removePrefix("~")
            } else {
                rawPath
            }
            if (expanded.startsWith("/")) File(expanded) else File(base, expanded)
        }
        val canonical = runCatching { candidate.canonicalFile }.getOrNull() ?: return null
        if (terminalBridge.isSensitivePath(canonical)) return null
        return canonical
    }

    private fun resolveWritableWorkspacePath(rawPath: String): File? {
        val candidate = if (rawPath.startsWith("/")) {
            File(rawPath)
        } else {
            File(terminalBridge.currentWorkingDirectory(), rawPath)
        }
        val canonical = runCatching { candidate.canonicalFile }.getOrNull() ?: return null
        if (terminalBridge.isSensitivePath(canonical)) return null
        return canonical
    }
}
