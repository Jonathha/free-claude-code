package com.example.fcc.ui.components

import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelTarget
import com.example.fcc.model.ReasoningPreference

internal val pickerEfforts = listOf(
    ReasoningPreference.LOW, ReasoningPreference.MEDIUM, ReasoningPreference.HIGH,
    ReasoningPreference.XHIGH, ReasoningPreference.MAX,
)

internal fun pickerEffort(pref: ReasoningPreference): ReasoningPreference = when (pref) {
    ReasoningPreference.CLIENT, ReasoningPreference.INHERIT -> ReasoningPreference.MEDIUM
    ReasoningPreference.OFF -> ReasoningPreference.LOW
    else -> pref
}

internal fun pickerEffortLabel(pref: ReasoningPreference): String = when (pickerEffort(pref)) {
    ReasoningPreference.XHIGH -> "Extra"
    ReasoningPreference.MAX -> "Máx"
    else -> pickerEffort(pref).label
}

private val gptVersion = Regex("^gpt-(\\d+)(?:\\.(\\d+))?(?:[-_].*)?$", RegexOption.IGNORE_CASE)
private fun modelVersion(ref: String): Int {
    val match = gptVersion.matchEntire(ref.substringAfter('/')) ?: return -1
    val major = match.groupValues[1].toIntOrNull() ?: return -1
    val minor = match.groupValues[2].toIntOrNull() ?: 0
    return major * 100 + minor
}

internal fun pickerModels(config: FccConfig, provider: String): List<String> {
    if (provider == "deepseek_web") return listOf("deepseek_web/deepseek-chat")
    val candidates = config.allModelRefs().filter { ModelTarget.fromRef(it).providerId == provider }.distinct()
    if (provider !in setOf("openai", "openai_api")) return candidates
    val supported = candidates.filter { modelVersion(it) >= 506 }
    val luna = supported.filter { modelVersion(it) == 600 }
        .minByOrNull { if (it.substringAfter('/').contains("luna", true)) 0 else if (it.substringAfter('/') in setOf("gpt-6", "gpt-6.0")) 1 else 2 }
    val newest = supported.filter { modelVersion(it) == 602 }
        .minByOrNull { if (it.substringAfter('/') == "gpt-6.2") 0 else 1 }
    val preferred = listOfNotNull(luna, newest)
    val current = config.model.takeIf { it in supported }
    val remaining = supported.filter { it !in preferred }.sortedByDescending(::modelVersion)
    val distinctVersions = remaining.filter { ref -> preferred.none { modelVersion(it) == modelVersion(ref) } }
    return (preferred + listOfNotNull(current) + distinctVersions + remaining).distinct().take(3)
}

internal fun pickerModelName(ref: String): String {
    val id = ref.substringAfter('/')
    if (ref.startsWith("deepseek_web/")) return "DeepSeek (automático)"
    if (ref.substringBefore('/') in setOf("openai", "openai_api")) {
        if (id in setOf("gpt-6", "gpt-6.0", "gpt-6.0-luna", "gpt-6-luna")) return "GPT-6.0 Luna"
        if (id == "gpt-6.2") return "GPT-6.2"
    }
    return id
}

internal fun pickerModelDescription(ref: String): String? = when {
    ref.startsWith("deepseek_web/") -> "Modelo selecionado automaticamente pelo site"
    pickerModelName(ref) == "GPT-6.0 Luna" -> "Para conversas e tarefas do dia a dia"
    pickerModelName(ref) == "GPT-6.2" -> "Para tarefas e análises complexas"
    else -> null
}
