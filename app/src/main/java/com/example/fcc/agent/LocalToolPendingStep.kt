package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import java.io.File

internal fun describePendingStepImpl(toolName: String, args: JsonObject): Triple<String, String, AgentStepIconKind> {
    return when (toolName) {
    "get_environment_capabilities" -> Triple(
        "Verificando capacidades do ambiente",
        "Workspace, binários e Shizuku",
        AgentStepIconKind.SHIELD,
    )
    "run_terminal_command" -> {
        val cmd = args["command"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty().trim()
        val preview = cmd.lineSequence().firstOrNull().orEmpty().take(48)
        val description = args["description"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim()?.take(160).orEmpty()
        val viaShizuku = args["use_shizuku"]?.jsonPrimitiveOrNull()?.booleanOrNull == true
        Triple(
            description.ifBlank { if (viaShizuku) "Executando via Shizuku" else "Executando comando local" },
            preview,
            AgentStepIconKind.TERMINAL,
        )
    }
    "verify_arm64_binary_execution" -> Triple(
        "Verificando execução ARM64",
        "Toybox do Android • SHA-256 • arquivos privados do app",
        AgentStepIconKind.TERMINAL,
    )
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
    "edit_file" -> {
        val path = args["path"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
        Triple("Editando arquivo", File(path).name, AgentStepIconKind.FILE)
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
    "web_search" -> Triple("Pesquisando na internet", args["query"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty().take(60), AgentStepIconKind.SEARCH)
    "git_clone" -> Triple("Clonando repositório", args["url"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty().take(60), AgentStepIconKind.TERMINAL)
    "run_subagent" -> Triple("Delegando análise", "", AgentStepIconKind.SEARCH)
    CONVERSATION_TITLE_TOOL -> Triple("Definindo título da conversa", "", AgentStepIconKind.FILE)
    "update_tasks" -> Triple("Atualizando tarefas", "", AgentStepIconKind.FILE)
    "recall_execution" -> Triple("Consultando execução anterior", "", AgentStepIconKind.SEARCH)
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
