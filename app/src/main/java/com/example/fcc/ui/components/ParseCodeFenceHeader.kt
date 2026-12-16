package com.example.fcc.ui.components

internal fun parseCodeFenceHeader(info: String): Pair<String, String> {
    if (info.isBlank()) return "" to "Código"

    val titleMatch = TITLE_ATTR_REGEX.find(info)
    val explicitTitle = titleMatch?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }

    val primaryToken = info.split(' ', '\t').firstOrNull().orEmpty().trim()
    if (primaryToken.contains(':')) {
        val lang = primaryToken.substringBefore(':').trim().lowercase()
        val name = primaryToken.substringAfter(':').trim()
            .ifBlank { explicitTitle ?: friendlyLanguageTitle(lang) }
        return lang to name
    }

    val lang = primaryToken.lowercase()
    val name = explicitTitle ?: friendlyLanguageTitle(lang)
    return lang to name
}
