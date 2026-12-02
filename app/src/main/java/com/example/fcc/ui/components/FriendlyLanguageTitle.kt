package com.example.fcc.ui.components

internal fun friendlyLanguageTitle(lang: String): String {
    if (lang.isBlank()) return "Código"
    return when (lang.lowercase()) {
        "kt", "kotlin" -> "Código Kotlin"
        "java" -> "Código Java"
        "py", "python" -> "Script Python"
        "js", "javascript" -> "Script JavaScript"
        "ts", "typescript" -> "Código TypeScript"
        "sh", "bash", "zsh" -> "Script Shell"
        "html" -> "Documento HTML"
        "css" -> "Folha de Estilo CSS"
        "json" -> "Dados JSON"
        "xml" -> "Arquivo XML"
        "sql" -> "Consulta SQL"
        else -> "Código ${lang.replaceFirstChar { it.uppercase() }}"
    }
}
