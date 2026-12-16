package com.example.fcc.model

private val gptPickerVersion = Regex("^gpt-(\\d+)(?:\\.(\\d+))?(?:[-_].*)?$", RegexOption.IGNORE_CASE)
private fun pickerVersion(ref: String): Pair<Int, Int>? {
    val match = gptPickerVersion.matchEntire(ref.substringAfter('/')) ?: return null
    val major = match.groupValues[1].toIntOrNull() ?: return null
    val minor = if (match.groupValues[2].isEmpty()) 0 else match.groupValues[2].toIntOrNull() ?: return null
    return major to minor
}

internal fun openAiPickerModelRefs(refs: List<String>, active: String? = null): List<String> {
    val supported = refs.distinct().filter { ref ->
        pickerVersion(ref)?.let { (major, minor) -> major > 5 || (major == 5 && minor >= 6) } == true
    }
    val luna = supported.filter { pickerVersion(it) == (6 to 0) }
        .minByOrNull { if (it.substringAfter('/').contains("luna", true)) 0 else if (it.substringAfter('/') in setOf("gpt-6", "gpt-6.0")) 1 else 2 }
    val newest = supported.filter { pickerVersion(it) == (6 to 2) }
        .minByOrNull { if (it.substringAfter('/') == "gpt-6.2") 0 else 1 }
    val preferred = listOfNotNull(luna, newest)
    val current = active?.takeIf { it in supported }
    val remaining = supported.filter { it !in preferred }.sortedWith(
        compareByDescending<String> { pickerVersion(it)?.first ?: -1 }
            .thenByDescending { pickerVersion(it)?.second ?: -1 },
    )
    val distinctVersions = remaining.filter { ref -> preferred.none { pickerVersion(it) == pickerVersion(ref) } }
    return (preferred + listOfNotNull(current) + distinctVersions + remaining).distinct().take(3)
}
