package com.example.fcc.diagnostics

internal fun exceptionSummary(error: Throwable): String {
    val parts = mutableListOf<String>()
    var current: Throwable? = error
    repeat(3) {
        val cause = current ?: return@repeat
        parts += cause.javaClass.name + ": " + frameSummary(cause.stackTrace)
        current = cause.cause.takeUnless { it === cause }
    }
    return parts.joinToString(" | Causa: ")
}

internal fun frameSummary(frames: Array<StackTraceElement>): String =
    frames.take(14).joinToString(" ← ") {
        it.className + "." + it.methodName + ":" + it.lineNumber
    }

private val statusPattern = Regex("\\b(?:http(?:/\\d(?:\\.\\d)?)?\\s+|status[=: ]+)([45]\\d\\d)\\b")

// Do not persist raw provider responses, chat text, URLs, headers or credentials.
internal fun diagnosticCategory(raw: String): String? {
    val text = raw.take(2048).lowercase(java.util.Locale.ROOT)
    val status = statusPattern
        .find(text)?.groupValues?.get(1)
    if (status != null) return "HTTP " + status
    return when {
        "outofmemory" in text || "out of memory" in text -> "Possível falta de memória"
        "timeout" in text || "timed out" in text -> "Tempo limite excedido"
        "compacta" in text || "compaction" in text -> "Compactação de contexto"
        "cancel" in text || "interromp" in text -> "Cancelamento/interrupção"
        "checkpoint" in text || "transcript" in text -> "Persistência de execução"
        "webview" in text -> "Evento WebView"
        "shizuku" in text -> "Evento Shizuku"
        "failed" in text || "falha" in text -> "Falha de operação"
        else -> null
    }
}
