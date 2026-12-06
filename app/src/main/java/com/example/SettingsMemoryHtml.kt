package com.example

import com.example.fcc.memory.MAX_PROJECT_MEMORY_CODE_POINTS
import com.example.fcc.memory.MemorySnapshot
import java.text.NumberFormat
import java.util.Locale

internal sealed interface MemorySettingsAction {
    data object Back : MemorySettingsAction
    data object Info : MemorySettingsAction
    data object Clear : MemorySettingsAction
    data class Delete(val id: String, val version: Long) : MemorySettingsAction

    companion object {
        private const val PREFIX = "fcc-memory://action/"
        private val deletePattern = Regex(
            "delete/([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})/([0-9]{1,19})",
        )

        fun fromUrl(url: String): MemorySettingsAction? {
            if (!url.startsWith(PREFIX)) return null
            val path = url.removePrefix(PREFIX)
            return when (path) {
                "back" -> Back
                "info" -> Info
                "clear" -> Clear
                else -> {
                    val (id, version) = deletePattern.matchEntire(path)?.destructured ?: return null
                    Delete(id, version.toLongOrNull() ?: return null)
                }
            }
        }
    }
}

internal fun settingsMemoryHtml(
    template: String,
    dark: Boolean,
    snapshot: MemorySnapshot,
    projectNames: Map<String, String>,
    unavailable: Boolean = false,
): String {
    val limit = MAX_PROJECT_MEMORY_CODE_POINTS
    val used = snapshot.used.coerceIn(0, limit)
    val numbers = NumberFormat.getIntegerInstance(Locale.forLanguageTag("pt-BR"))
    val list = buildString {
        if (unavailable) {
            append("<section class=\"card empty\">Não foi possível ler as anotações. Volte e abra a tela para tentar novamente.</section>")
            append("<section class=\"card\"><a class=\"clear\" href=\"fcc-memory://action/clear\">Apagar toda a memória</a></section>")
        } else if (snapshot.entries.isEmpty()) {
            append("<section class=\"card empty\">Nenhuma anotação salva ainda.</section>")
        } else {
            snapshot.entries.groupBy { it.scope }.forEach { (scope, notes) ->
                val name = projectNames[scope]?.takeIf { it.isNotBlank() } ?: "Projeto sem título"
                append("<section><h2>${escapeMemoryHtml(name)}</h2><div class=\"card\">")
                notes.forEach { note ->
                    val action = "fcc-memory://action/delete/${note.id}/${note.version}"
                    append("<article><p class=\"note\">${escapeMemoryHtml(note.text)}</p>")
                    if (MemorySettingsAction.fromUrl(action) is MemorySettingsAction.Delete) {
                        append("<a class=\"delete\" href=\"$action\">Apagar anotação</a>")
                    }
                    append("</article>")
                }
                append("</div></section>")
            }
            append("<section class=\"card\"><a class=\"clear\" href=\"fcc-memory://action/clear\">Apagar toda a memória</a></section>")
        }
    }
    return template
        .replace("__THEME_CLASS__", if (dark) "dark" else "light")
        .replace("__MEMORY_USAGE__", if (unavailable) "— / ${numbers.format(limit)}" else "${numbers.format(used)} / ${numbers.format(limit)}")
        .replace("__MEMORY_USED__", used.toString())
        .replace("__MEMORY_LIMIT__", limit.toString())
        .replace("__MEMORY_LIST__", list)
}

private fun escapeMemoryHtml(value: String): String = buildString(value.length) {
    value.forEach {
        append(when (it) {
            '&' -> "&amp;"
            '<' -> "&lt;"
            '>' -> "&gt;"
            '"' -> "&quot;"
            '\'' -> "&#39;"
            else -> it
        })
    }
}
