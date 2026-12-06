package com.example

import java.util.Locale

internal fun settingsHtml(template: String, dark: Boolean, themeMode: String): String {
    var html = template.replace("__THEME_CLASS__", if (dark) "dark" else "light")
    listOf("LIGHT", "DARK", "SYSTEM").forEach { mode ->
        val selected = mode == themeMode.uppercase(Locale.ROOT)
        html = html.replace("__${mode}_SELECTED__", if (selected) "is-selected" else "")
            .replace("__${mode}_PRESSED__", selected.toString())
    }
    return html
}
