package com.example.fcc.diagnostics

internal fun exceptionSummary(error: Throwable): String {
    val parts = mutableListOf<String>()
    var current: Throwable? = error
    repeat(3) {
        val cause = current ?: return@repeat
        val category = cause.message?.let { diagnosticCategory(it) }
        parts += cause.javaClass.name + category?.let { " | $it" }.orEmpty() +
            ": " + frameSummary(cause.stackTrace)
        current = cause.cause.takeUnless { it === cause }
    }
    return parts.joinToString(" | Causa: ")
}

private fun StackTraceElement.diagnosticLocation(): String =
    className + "." + methodName + " (" + (fileName ?: "arquivo indisponível") +
        (if (lineNumber >= 0) ":$lineNumber)" else ")")

internal fun frameSummary(frames: Array<StackTraceElement>): String {
    val first = frames.take(14)
    val appFrame = frames.firstOrNull { it.className.startsWith("com.example.fcc.") }
    val selected = if (appFrame != null && appFrame !in first) listOf(appFrame) + first else first
    return selected.joinToString(" ← ") { it.diagnosticLocation() }
}

internal fun diagnosticOrigin(frames: Array<StackTraceElement>): String? =
    frames.firstOrNull {
        it.className.startsWith("com.example.") &&
            !it.className.startsWith("com.example.fcc.diagnostics.DiagnosticLog") &&
            !it.className.startsWith("com.example.fcc.proxy.ProxyLogBuffer")
    }?.diagnosticLocation()

private val statusPattern = Regex("\\b(?:http(?:/\\d(?:\\.\\d)?)?\\s+|status[=: ]+)([45]\\d\\d)\\b")

// Do not persist raw provider responses, chat text, URLs, headers or credentials.
internal fun diagnosticCategory(raw: String, tag: String = ""): String? {
    val text = raw.take(2048).lowercase(java.util.Locale.ROOT)
    val status = statusPattern
        .find(text)?.groupValues?.get(1)
    val deepSeek = tag.equals("DeepSeek-Web", ignoreCase = true) || "deepseek_web/" in text
    val cause = if (deepSeek) deepSeekDiagnosticCause(text) else null
    if ("challenge_required" in text) return if (status == null) "Verificação exigida pelo provedor" else "HTTP $status | Verificação exigida pelo provedor"
    if (status != null) return if (cause == null) "HTTP " + status else "HTTP " + status + " | " + cause
    if (cause != null) return cause
    return when {
        "outofmemory" in text || "out of memory" in text -> "Possível falta de memória"
        "timeout" in text || "timed out" in text || "tempo esgotado" in text || "tempo limite" in text -> "Tempo limite excedido"
        "connection reset" in text || "broken pipe" in text || "unexpected end of stream" in text -> "Conexão interrompida"
        "no space left" in text || "enospc" in text -> "Armazenamento insuficiente"
        "permission denied" in text || "acesso negado" in text -> "Permissão negada"
        "networkerror" in text || "network error" in text || "falha de rede" in text -> "Falha de comunicação"
        "compacta" in text || "compaction" in text -> "Compactação de contexto"
        "cancel" in text || "interromp" in text -> "Cancelamento/interrupção"
        "checkpoint" in text || "transcript" in text -> "Persistência de execução"
        "webview" in text -> "Evento WebView"
        "shizuku" in text -> "Evento Shizuku"
        "failed" in text || "falha" in text -> "Falha de operação"
        else -> null
    }
}

private fun deepSeekDiagnosticCause(text: String): String? = when {
    "a última solicitação ainda não foi confirmada" in text -> "Solicitação anterior sem confirmação"
    "não foi possível associar a próxima etapa" in text -> "Prefixo confirmado divergiu da continuação"
    "continuidade do deepseek web não confirmada" in text -> "Vínculo de continuidade não confirmado"
    "sessão original da ferramenta não está disponível" in text -> "Sessão original da ferramenta indisponível"
    "edição deepseek sem confirmação" in text -> "Edição remota não confirmada"
    "não foi possível associar com segurança a mensagem" in text -> "Alvo da edição não confirmado"
    "contexto da memória foi removido" in text -> "Contexto de memória alterado"
    "contexto original da mensagem não está disponível" in text -> "Contexto original indisponível"
    "não foi possível reformular a chamada" in text -> "Reformulação não associada à sessão"
    "não foi possível continuar o chat editado" in text -> "Continuidade da edição não confirmada"
    "continuando chat existente" in text -> "Continuação da conversa existente"
    "iniciando sessão:" in text -> "Preparação de sessão"
    "continuidade legada confirmada" in text || "conclusão confirmada no histórico" in text -> "Histórico remoto confirmado"
    "falha ao persistir a associação" in text || "falha ao persistir o prefixo" in text -> "Falha na persistência da continuidade"
    "campo de mensagem ausente ou ambíguo" in text ||
        "não exibiu o campo de mensagem" in text -> "Campo de mensagem ausente ou ambíguo"
    "conteúdo ou botão de envio não confirmado" in text ||
        "campo ou o botão de envio" in text -> "Conteúdo ou botão de envio não confirmado"
    "modo search" in text && ("confirmar" in text || "reativado" in text) -> {
        val state = Regex("""\((missing|pending|invalid|failed|ambiguous|hidden-on|no-state)\)""").find(text)?.groupValues?.get(1)
        "Modo Search não confirmado" + when (state) {
            "missing" -> " (controle ausente)"
            "ambiguous" -> " (mais de um controle compatível)"
            "hidden-on" -> " (controle oculto com Search ligado)"
            "no-state" -> " (controle sem aria-pressed)"
            "pending" -> " (aguardando alteração)"
            "invalid" -> " (estado inválido)"
            "failed" -> " (falha no controle)"
            else -> ""
        }
    }
    "chat remoto mudou" in text || "chat do deepseek mudou" in text -> "Conversa remota mudou durante a operação"
    "armazenamento da sessão indisponível" in text ||
        "sem uma sessão local disponível" in text -> "Armazenamento da sessão indisponível"
    "sessão deepseek web expirada" in text || "solicitou novo login" in text ||
        "redirecionado para login" in text || "conta deepseek web não conectada" in text ||
        "conta deepseek web desconectada" in text -> "Sessão exige autenticação"
    "origem do deepseek incompatível" in text -> "Origem da página incompatível"
    "página html em vez da resposta" in text -> "Resposta HTML inesperada"
    "responsetype incompatível" in text -> "Formato XHR incompatível com SSE"
    "falha lendo sse" in text -> "Falha ao ler a resposta SSE"
    "envio iniciado, mas nenhuma resposta compatível" in text -> "Envio iniciado sem confirmação da resposta"
    "tempo esgotado aguardando início" in text -> "Tempo limite antes do início da resposta"
    "tempo esgotado na requisição sse" in text -> "Tempo limite na resposta SSE"
    "encerrou sem resposta" in text -> "Fluxo encerrou sem resposta"
    "resposta do deepseek web interrompida" in text -> "Resposta interrompida antes da conclusão"
    "renderer encerrado" in text || "webview do deepseek foi encerrada" in text -> "Processo WebView encerrado"
    "erro ao carregar página" in text || "não foi possível carregar chat.deepseek.com" in text -> "Falha ao carregar página do DeepSeek"
    "controlador da interface do deepseek" in text -> "Controlador da interface não inicializado"
    "não foi possível preparar uma conversa nova" in text -> "Falha ao preparar nova conversa"
    "não foi possível preparar o chat anterior" in text ||
        "não foi possível reabrir o chat anterior" in text -> "Falha ao reabrir conversa anterior"
    "editor" in text && ("não ficou pronto" in text || "indisponível" in text || "não está disponível" in text) -> "Editor de mensagem indisponível"
    "mensagem original não localizada" in text || "não foi possível distinguir a mensagem original" in text ||
        "mais de uma mensagem corresponde" in text || "não pôde ser identificado de forma única" in text -> "Mensagem original não identificada com segurança"
    "bloco original mudou" in text || "bloco de edição mudou" in text ||
        "não corresponde à mensagem original" in text -> "Conteúdo original da edição não confirmado"
    "typeerror" in text || "cannot read properties" in text ||
        "is not a function" in text -> "Erro JavaScript de compatibilidade"
    "falha de rede" in text || "failed to fetch" in text ||
        "networkerror" in text || "network error" in text -> "Falha de comunicação"
    else -> null
}
